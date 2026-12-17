import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.Properties;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.imageio.ImageIO;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;

/** Prepares an isolated APK build using the Fantasy art and starting board. */
public class PrepareFantasy {
    private static final String TITLE = "Rocket Island Fantasy Spain";
    private static final String[] MAPS = {"puerto", "caldera", "hielo", "congreso"};
    private static final String MAIN = "com.hg.android.cocos2dx.hgext.Main";
    private static final String BRIDGE = "Lcom/hg/rocketislandfree/fantasy/EngineBridge;";
    private static final int MAP_OFFSET = 0xEDD44;
    private static final int MAP_SIZE = 188;
    private static final String ORIGINAL_MAP_SHA =
        "799d2bd117e04d7aea91f3abf11e57b5dc744e306e86e1c02c4724f9dedf78e8";

    public static void main(String[] args) throws Exception {
        Path apk = Path.of(args[0]);
        Path project = Path.of(args[1]);
        if (args[2].equals("vapor")) {
            var atlas=image(project.resolve("art/talleres.png"));
            int[] edges={0,397,806,atlas.getHeight()};
            int[] cols={0,404,824,atlas.getWidth()};
            for(int i=0;i<9;i++){
                int x=i%3,y=i/3;
                var sprite=trimAlpha(atlas.getSubimage(cols[x],edges[y],cols[x+1]-cols[x],edges[y+1]-edges[y]));
                ImageIO.write(sprite,"png",apk.resolve("pieza"+i+".png").toFile());
            }
            var regions=image(project.resolve("art/regiones.png"));
            int[] horizontal={0,472,890,regions.getWidth()},vertical={0,411,811,regions.getHeight()};
            for(int i=0;i<9;i++){
                int x=i%3,y=i/3;
                var sprite=trimAlpha(regions.getSubimage(horizontal[x],vertical[y],
                        horizontal[x+1]-horizontal[x],vertical[y+1]-vertical[y]));
                ImageIO.write(sprite,"png",apk.resolve("zona"+i+".png").toFile());
            }
            var crew=image(project.resolve("art/tripulacion.png"));
            int[] bounds={0,759,1460,crew.getWidth()};
            for(int i=0;i<3;i++){
                var member=trimAlpha(crew.getSubimage(bounds[i],0,bounds[i+1]-bounds[i],crew.getHeight()));
                ImageIO.write(member,"png",apk.resolve("lunar"+i+".png").toFile());
            }
            // Short original synthesised cues, with a soft attack and release.
            for(int i=0;i<4;i++){
                int length=new int[]{2000,5300,21000,10500}[i];
                var buf=ByteBuffer.allocate(44+length*2).order(ByteOrder.LITTLE_ENDIAN);
                buf.put("RIFF".getBytes()).putInt(36+length*2).put("WAVEfmt ".getBytes())
                    .putInt(16).putShort((short)1).putShort((short)1).putInt(24000).putInt(48000)
                    .putShort((short)2).putShort((short)16).put("data".getBytes()).putInt(length*2);
                var noise=new java.util.Random(1492);
                double low=0;
                for(int n=0;n<length;n++){
                    double t=n/24000.,p=(double)n/length;
                    low=low*.89+.11*(noise.nextDouble()*2-1);
                    double signal=switch(i){
                        case 0 -> Math.sin(6.283*620*t);
                        case 1 -> .65*Math.sin(6.283*440*t)+.35*Math.sin(6.283*660*t);
                        case 2 -> .33*Math.sin(6.283*t*(160+450*p))+1.6*low;
                        default -> .42*Math.sin(6.283*t*(135-70*p))+1.6*low;
                    };
                    buf.putShort((short)(13000*signal*Math.min(1,p*35)*Math.pow(1-p,i==2?1:2)));
                }
                Files.write(apk.resolve("sound"+i+".wav"),buf.array());
            }
            Path art = project.resolve("art");
            writePortraits(project, apk, "retratos-reyes.png", "isabel", "fernando");
            writePortraits(project, apk, "retratos-futuro.png", "pedro", "pintor", "epstein");
            writePortraits(project, apk, "retratos-pleno.png", "vaina", null, "abascal");
            writePortraits(project, apk, "retratos-memes.png", "musk", "feijoo");
            for (String track : new String[]{"himno.ogg","marcha.ogg"})
                Files.copy(project.resolve(track), apk.resolve(track), StandardCopyOption.REPLACE_EXISTING);
            var places = image(art.resolve("paisajes.png"));
            int w = places.getWidth()/3;
            for (int i=0;i<3;i++)
                ImageIO.write(trimAlpha(places.getSubimage(i*w,0,w,places.getHeight())), "png", apk.resolve(MAPS[i]+".png").toFile());
            for (String name : new String[]{"bilbao","palma","ordesa","luna","reyes","congreso","grabado","titulo-fantasy-spain","leon","invernadero"}) {
                var source = trimAlpha(image(art.resolve(name+".png")));
                int limit = name.equals("leon") || name.equals("invernadero") ? 384 : 1440;
                double ratio = Math.min(1., (double)limit / Math.max(source.getWidth(),source.getHeight()));
                var result = new BufferedImage((int)(source.getWidth()*ratio),(int)(source.getHeight()*ratio),BufferedImage.TYPE_INT_ARGB);
                var g = graphics(result);
                g.drawImage(source,0,0,result.getWidth(),result.getHeight(),null);
                g.dispose();
                ImageIO.write(result,"png",apk.resolve(name+".png").toFile());
                if (name.equals("leon")) {
                    var icon = new BufferedImage(192,192,BufferedImage.TYPE_INT_ARGB);
                    var brush = graphics(icon);
                    brush.setColor(new Color(32,51,59));
                    brush.fillOval(0,0,192,192);
                    fit(brush,result,16,12,160,164,false);
                    brush.dispose();
                    ImageIO.write(icon,"png",Files.createDirectories(apk.getParent().resolve("res/drawable")).resolve("emblema.png").toFile());
                }
            }
            return;
        }
        if (args[2].equals("campana")) prepareCampaign(apk, project);
        else prepareIsland(apk, project, args[2], false);
    }

    private static void prepareCampaign(Path apk, Path project) throws Exception {
        Path variants = Files.createTempDirectory(apk.getParent(), "mapas-");
        try {
            for (int i = 1; i < MAPS.length; i++) {
                Path copy = variants.resolve(MAPS[i]);
                try (var files = Files.walk(apk)) {
                    for (Path path : files.filter(Files::isRegularFile).toList()) {
                        Path target = copy.resolve(apk.relativize(path));
                        Files.createDirectories(target.getParent());
                        Files.copy(path, target);
                    }
                }
                prepareIsland(copy, project, MAPS[i], false);
            }
            prepareIsland(apk, project, MAPS[0], true);
            Path assets = apk.resolve("assets");
            Path story = assets.resolve("fantasy");
            Path libs = apk.resolve("lib/armeabi-v7a");
            Files.createDirectories(story.resolve("mapas"));
            var mapData = properties(project.resolve("islas.properties"));
            StringBuilder names = new StringBuilder();
            for (String id : MAPS) {
                names.append(id).append('|').append(required(mapData, id + ".name")).append('\n');
                if (id.equals(MAPS[0])) continue;
                Path variant = variants.resolve(id);
                Files.copy(variant.resolve("lib/armeabi-v7a/libmain.so"), libs.resolve("libmain_" + id + ".so"));
                Path mapStory = story.resolve(id);
                Files.createDirectories(mapStory);
                Path variantAssets = variant.resolve("assets");
                for (String name : new String[]{"portadas.txt", "dialogos.txt", "escenario.jpg",
                        "portada-1.jpg", "portada-2.jpg", "portada-3.jpg", "portada-4.jpg"}) {
                    Files.copy(variantAssets.resolve("fantasy").resolve(name), mapStory.resolve(name));
                }
                writeMapOverlay(assets, variantAssets, story.resolve("mapas").resolve(id + ".zip"));
            }
            Files.writeString(story.resolve("mapas.txt"), names.toString());
            patchCampaignBridge(apk);
        } finally {
            try (var files = Files.walk(variants)) {
                for (Path path : files.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }
    }

    private static void writeMapOverlay(Path base, Path variant, Path output) throws IOException {
        try (var zip = new ZipOutputStream(Files.newOutputStream(output))) {
            for (String folder : new String[]{"images", "l10n"}) {
                try (var files = Files.walk(variant.resolve(folder))) {
                    for (Path path : files.filter(Files::isRegularFile).sorted().toList()) {
                        Path name = variant.relativize(path);
                        if (Files.mismatch(path, base.resolve(name)) == -1) continue;
                        zip.putNextEntry(new ZipEntry("assets/" + name.toString().replace('\\', '/')));
                        Files.copy(path, zip);
                        zip.closeEntry();
                    }
                }
            }
        }
    }

    private static void patchCampaignBridge(Path apk) throws IOException {
        Path smali = apk.resolve("smali");
        Path main = smali.resolve("com/hg/android/cocos2dx/hgext/Main.smali");
        replaceSmali(main,
                "    const-string v10, \"main\"\n\n    invoke-static {v10}, Ljava/lang/System;->loadLibrary(Ljava/lang/String;)V",
                "    invoke-static {p0}, " + BRIDGE + "->select(Landroid/app/Activity;)Ljava/lang/String;\n"
                + "    move-result-object v10\n\n    invoke-static {v10}, Ljava/lang/System;->loadLibrary(Ljava/lang/String;)V");
        replaceSmali(main,
                "    invoke-virtual {p0, p1}, Lcom/hg/android/cocos2dx/hgext/Main;->setContentView(Landroid/view/View;)V",
                "    invoke-static {p0, p1}, " + BRIDGE + "->attachGame(Landroid/app/Activity;Landroid/view/View;)V");
        Path cocos = smali.resolve("org/cocos2dx/lib/Cocos2dxActivity.smali");
        replaceSmali(cocos, "    iget-object v0, v1, Landroid/content/pm/ApplicationInfo;->sourceDir:Ljava/lang/String;",
                "    iget-object v0, v1, Landroid/content/pm/ApplicationInfo;->sourceDir:Ljava/lang/String;\n"
                + "    invoke-static {p0, v0}, " + BRIDGE + "->assetPath(Landroid/content/Context;Ljava/lang/String;)Ljava/lang/String;\n"
                + "    move-result-object v0");
        String packageField = "    sget-object v0, Lorg/cocos2dx/lib/Cocos2dxActivity;->packageName:Ljava/lang/String;";
        replaceSmali(cocos, packageField, packageField + "\n"
                + "    invoke-static {v0}, " + BRIDGE + "->savePackage(Ljava/lang/String;)Ljava/lang/String;\n"
                + "    move-result-object v0");
        Path packageDir = smali.resolve("com/hg/rocketislandfree/fantasy");
        Files.createDirectories(packageDir);
        for (String island : MAPS) {
            Files.writeString(packageDir.resolve("Mapa_" + island + ".smali"), """
                .class public Lcom/hg/rocketislandfree/fantasy/Mapa_%s;
                .super Lcom/hg/android/cocos2dx/hgext/Main;

                .method public constructor <init>()V
                    .locals 0
                    invoke-direct {p0}, Lcom/hg/android/cocos2dx/hgext/Main;-><init>()V
                    return-void
                .end method
                """.formatted(island));
        }
        Path libs = apk.resolve("lib/armeabi-v7a");
        for (String island : MAPS) {
            Path library = libs.resolve(island.equals(MAPS[0]) ? "libmain.so" : "libmain_" + island + ".so");
            persistRocketCount(library);
        }
    }

    private static void replaceSmali(Path file, String oldCode, String newCode) throws IOException {
        String code = Files.readString(file).replace("\r\n", "\n");
        int location = code.indexOf(oldCode);
        if (location < 0 || code.indexOf(oldCode, location + oldCode.length()) >= 0)
            throw new IOException("No se identificó un punto único para conectar " + file);
        Files.writeString(file, code.substring(0, location) + newCode + code.substring(location + oldCode.length()));
    }

    private static void prepareIsland(Path apk, Path project, String island, boolean campaign) throws Exception {
        var story = properties(project.resolve("guion.properties"));
        var maps = properties(project.resolve("islas.properties"));
        String name = required(maps, island + ".name");
        Path images = apk.resolve("assets/images");
        Path art = project.resolve("art");
        var logo = trimAlpha(image(art.resolve("titulo-fantasy-spain.png")));
        var glasshouse = trimAlpha(image(art.resolve("invernadero.png")));
        var woodcut = image(art.resolve("grabado.png"));
        boolean congress = island.equals("congreso");
        var palace = image(art.resolve("congreso.png"));
        var lion = trimAlpha(image(art.resolve("leon.png")));
        var kings = image(art.resolve("reyes.png"));
        var places = image(art.resolve("paisajes.png"));
        int column = switch (island) {
            case "puerto" -> 0;
            case "caldera" -> 1;
            case "hielo" -> 2;
            case "congreso" -> 0;
            default -> throw new IllegalArgumentException("Isla no reconocida: " + island);
        };
        int segment = places.getWidth() / 3;
        var landmark = congress ? lion : trimAlpha(places.getSubimage(column * segment, 0, segment, places.getHeight()));
        prepareStory(apk.resolve("assets/fantasy"), project, story, island, kings, palace, logo, landmark, woodcut, glasshouse, lion);

        for (String scale : new String[]{"", "-hd"}) {
            var menu = new Atlas(images, "menu" + scale);
            menu.place("title_01.png", logo, false);
            var sky = menu.frame("menu_sky_01.png");
            int skyWidth = scale.isEmpty() ? 720 : 1440;
            menu.expandSky(menuBackdrop(skyWidth, sky.height, kings));
            menu.hidePrefix("menu_girl_");
            menu.hidePrefix("menu_rockets_");
            menu.hidePrefix("menu_island_");
            menu.save();

            var intro = new Atlas(images, "intro" + scale);
            for (int page = 1; page <= 4; page++) {
                String frame = "newspaper_0" + page + ".png";
                var bounds = intro.frame(frame);
                String prefix = congress ? "pleno." : "";
                String headline = required(story, prefix + "title." + page);
                String body = required(story, prefix + "text." + page);
                var pageArt = congress ? (page == 4 ? lion : palace) : (page == 4 ? glasshouse : woodcut);
                intro.place(frame, newspaper(bounds.width, bounds.height, page,
                        required(story, "paper"), headline, body, name, pageArt, congress), false);
            }
            intro.save();

            var tiles = new Atlas(images, "tiles" + scale);
            tiles.place("building_1.png", glasshouse, true);
            if (congress) {
                String[] seatFrames = {"water.png", "sand.png", "grass.png", "grass_a.png", "grass_b.png"};
                int[] seatColors = {0x655761, 0x8b654f, 0x9a3650, 0x9a3650, 0x9a3650};
                for (int i = 0; i < seatFrames.length; i++) {
                    var slot = tiles.frame(seatFrames[i]);
                    tiles.place(seatFrames[i], floorHex(slot.width, slot.height, seatColors[i], i > 1), true);
                }
                tiles.place("rocket.png", lion, true);
                tiles.place("rocket_spec.png", lion, true);
                tiles.hidePrefix("water_01.");
                tiles.hidePrefix("water_02.");
                tiles.hidePrefix("waterborder_");
            }
            tiles.save();

            var hud = new Atlas(images, "hud" + scale);
            hud.decorate("border_ro.png", landmark, .38, .07, .58, .69, 1f);
            var portr = image(art.resolve(congress ? "retratos-pleno.png" : "retratos-reyes.png"));
            hud.place("tutorial_char_01.png", cutPortrait(portr, congress ? 3 : 2, 0, congress), true);
            hud.save();
        }

        String[] palette = required(maps, island + ".sea").split(",");
        int near = Integer.parseInt(palette[0], 16);
        int far = Integer.parseInt(palette[1], 16);
        Path engine = apk.resolve("lib/armeabi-v7a/libmain.so");
        editCode(engine, new int[]{0xF830C}, new String[]{"9a99193e"}, "00000000");
        // The dedicated story screen owns the newspaper sequence. Splash now opens the native menu.
        editCode(engine, new int[]{0xE7C1A}, new String[]{"10f04ff8"}, "12f0e9fd");
        if (congress) {
            putChamberBackdrop(images, palace, engine);
        } else {
            makeSea(images.resolve("background_seabed.png"), near, far, 0);
            makeSea(images.resolve("background_water_01.png"), near, far, 1);
            makeSea(images.resolve("background_water_02.png"), near, far, 2);
        }

        applyStartingBoard(engine, required(maps, island + ".map"));
        applyIdentity(apk, island, name, campaign);
        Files.copy(project.resolve("menu-silencio.ogg"), apk.resolve("assets/sounds/menu_loop.ogg"),
                   StandardCopyOption.REPLACE_EXISTING);
        Files.copy(project.resolve("himno.ogg"), apk.resolve("assets/fantasy/himno.ogg"),
                   StandardCopyOption.REPLACE_EXISTING);
    }

    private static void prepareStory(Path out, Path project, Properties story, String island,
                                     BufferedImage kings, BufferedImage palace, BufferedImage logo,
                                     BufferedImage landmark, BufferedImage woodcut, BufferedImage glasshouse,
                                     BufferedImage lion) throws Exception {
        Files.createDirectories(out);
        boolean congress = island.equals("congreso");
        var scripts = properties(project.resolve("dialogos.properties"));
        StringBuilder papers = new StringBuilder();
        for (int i = 1; i <= 4; i++) {
            String key = (congress ? "pleno." : "");
            papers.append(required(story, key + "title." + i)).append('|')
                  .append(required(story, key + "text." + i)).append('\n');
            var vignette = congress ? (i == 4 ? lion : palace) : (i == 4 ? glasshouse : woodcut);
            writeJpg(vignette, out.resolve("portada-" + i + ".jpg"), 650, 290, new Color(233, 198, 140));
        }
        Files.writeString(out.resolve("portadas.txt"), papers.toString());
        StringBuilder dialogue = new StringBuilder();
        for (int i = 1; scripts.containsKey(island + "." + i); i++) {
            dialogue.append(required(scripts, island + "." + i)).append('\n');
        }
        if (dialogue.isEmpty()) throw new IllegalArgumentException("Falta el diálogo de " + island);
        Files.writeString(out.resolve("dialogos.txt"), dialogue.toString());
        writeJpg(kings, out.resolve("reyes.jpg"), 1280, 960, new Color(42, 67, 64));
        writeJpg(congress ? palace : landmark, out.resolve("escenario.jpg"), 1024, 768,
                 new Color(43, 36, 26));
        var smallLogo = new BufferedImage(820, 340, BufferedImage.TYPE_INT_ARGB);
        var g = graphics(smallLogo);
        fit(g, logo, 0, 0, 820, 340, false);
        g.dispose();
        ImageIO.write(smallLogo, "PNG", out.resolve("titulo.png").toFile());
        writePortraits(project, out, "retratos-reyes.png", "isabel", "fernando");
        writePortraits(project, out, "retratos-futuro.png", "pedro", "pintor", "epstein");
        writePortraits(project, out, "retratos-pleno.png", "vaina", null, "abascal");
        writePortraits(project, out, "retratos-memes.png", "musk", "feijoo");
    }

    private static BufferedImage cutPortrait(BufferedImage sheet, int count, int index, boolean isolate) {
        var crop = sheet.getSubimage(index * sheet.getWidth() / count, 0, sheet.getWidth() / count, sheet.getHeight());
        return trimAlpha(isolate ? largestSilhouette(crop) : crop);
    }

    private static BufferedImage largestSilhouette(BufferedImage crop) {
        int w = crop.getWidth(), h = crop.getHeight();
        int[] work = new int[w * h];
        int[] pixels = crop.getRGB(0, 0, w, h, null, 0, w);
        boolean[] seen = new boolean[pixels.length];
        int[] best = {};
        for (int at = 0; at < pixels.length; at++) {
            if (seen[at] || (pixels[at] >>> 24) < 20) continue;
            int n = 1;
            work[0] = at;
            seen[at] = true;
            for (int j = 0; j < n; j++) {
                int p = work[j], x = p % w, y = p / w;
                if (x > 0) n = enqueue(p - 1, pixels, seen, work, n);
                if (x + 1 < w) n = enqueue(p + 1, pixels, seen, work, n);
                if (y > 0) n = enqueue(p - w, pixels, seen, work, n);
                if (y + 1 < h) n = enqueue(p + w, pixels, seen, work, n);
            }
            if (n > best.length) best = Arrays.copyOf(work, n);
        }
        var clean = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int p : best) clean.setRGB(p % w, p / w, pixels[p]);
        return clean;
    }

    private static int enqueue(int p, int[] pixels, boolean[] seen, int[] work, int n) {
        if (!seen[p] && (pixels[p] >>> 24) >= 20) {
            seen[p] = true;
            work[n++] = p;
        }
        return n;
    }

    private static void writePortraits(Path project, Path out, String file, String... names) throws IOException {
        var sheet = image(project.resolve("art").resolve(file));
        for (int i = 0; i < names.length; i++) {
            if (names[i] == null) continue;
            var portrait = cutPortrait(sheet, names.length, i, file.equals("retratos-pleno.png"));
            var small = new BufferedImage(440, 600, BufferedImage.TYPE_INT_ARGB);
            var g = graphics(small);
            fit(g, portrait, 0, 0, 440, 600, true);
            g.dispose();
            ImageIO.write(small, "PNG", out.resolve("retrato-" + names[i] + ".png").toFile());
        }
    }

    private static void writeJpg(BufferedImage source, Path output, int width, int height, Color base) throws IOException {
        var rgb = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        var g = graphics(rgb);
        g.setColor(base);
        g.fillRect(0, 0, width, height);
        fit(g, source, 0, 0, width, height, false);
        g.dispose();
        ImageIO.write(rgb, "JPEG", output.toFile());
    }

    private static Properties properties(Path file) throws IOException {
        var result = new Properties();
        try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            result.load(reader);
        }
        return result;
    }

    private static String required(Properties p, String key) {
        String value = p.getProperty(key);
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Falta " + key);
        return value;
    }

    private static BufferedImage image(Path file) throws IOException {
        var data = ImageIO.read(file.toFile());
        if (data == null) throw new IOException("PNG no válido: " + file);
        return data;
    }

    private static Graphics2D graphics(BufferedImage target) {
        var g = target.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        return g;
    }

    private static BufferedImage trimAlpha(BufferedImage in) {
        int minX = in.getWidth(), minY = in.getHeight(), maxX = -1, maxY = -1;
        for (int y = 0; y < in.getHeight(); y++) {
            for (int x = 0; x < in.getWidth(); x++) {
                if ((in.getRGB(x, y) >>> 24) < 16) continue;
                minX = Math.min(minX, x);
                maxX = Math.max(maxX, x);
                minY = Math.min(minY, y);
                maxY = Math.max(maxY, y);
            }
        }
        if (maxX < 0) throw new IllegalArgumentException("La ilustración está vacía");
        return in.getSubimage(minX, minY, maxX - minX + 1, maxY - minY + 1);
    }

    private static void fit(Graphics2D g, BufferedImage in, int x, int y, int width, int height, boolean bottom) {
        double scale = Math.min((double) width / in.getWidth(), (double) height / in.getHeight());
        int w = (int) Math.round(in.getWidth() * scale);
        int h = (int) Math.round(in.getHeight() * scale);
        g.drawImage(in, x + (width - w) / 2, y + (bottom ? height - h : (height - h) / 2), w, h, null);
    }

    private static void centered(Graphics2D g, String text, int y, int size, boolean bold, int maxWidth) {
        g.setFont(new Font("Serif", bold ? Font.BOLD : Font.PLAIN, size));
        while (g.getFontMetrics().stringWidth(text) > maxWidth) {
            g.setFont(g.getFont().deriveFont((float) --size));
        }
        g.drawString(text, (310 - g.getFontMetrics().stringWidth(text)) / 2, y);
    }

    private static void paragraph(Graphics2D g, String text, int x, int y, int width) {
        for (int size = 13; size >= 10; size--) {
            g.setFont(new Font("Serif", Font.PLAIN, size));
            var lines = new java.util.ArrayList<String>();
            String line = "";
            for (String word : text.split(" ")) {
                String candidate = line.isEmpty() ? word : line + " " + word;
                if (!line.isEmpty() && g.getFontMetrics().stringWidth(candidate) > width) {
                    lines.add(line);
                    line = word;
                } else {
                    line = candidate;
                }
            }
            lines.add(line);
            int gap = size + 2;
            if (y + gap * (lines.size() - 1) <= 222) {
                for (int row = 0; row < lines.size(); row++) {
                    g.drawString(lines.get(row), x, y + row * gap);
                }
                return;
            }
        }
        throw new IllegalArgumentException("La portada no tiene espacio para todo el texto");
    }

    private static BufferedImage newspaper(int width, int height, int page, String paper, String title,
                                           String text, String island, BufferedImage artwork, boolean congress) {
        var out = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        var g = graphics(out);
        g.scale(width / 310.0, height / 256.0);
        g.setPaint(new GradientPaint(0, 0, new Color(247, 221, 165), 300, 250, new Color(222, 179, 117)));
        g.fillRect(0, 0, 310, 256);
        g.setColor(new Color(65, 37, 24));
        g.drawRect(8, 8, 293, 239);
        centered(g, paper, 28, 20, true, 275);
        centered(g, "Edición extraordinaria  /  " + island + "  /  " + page + " de 4", 42, 10, false, 278);
        g.drawLine(15, 47, 295, 47);
        centered(g, title, 67, 20, true, 278);
        fit(g, artwork, 15, 75, 280, 76, false);
        g.drawLine(15, 155, 295, 155);
        paragraph(g, text, 17, 171, 276);
        g.drawLine(15, 227, 295, 227);
        centered(g, (congress ? "2026" : "1492") + " ALTERNATIVO", 240, 10, true, 273);
        g.dispose();
        return out;
    }

    private static BufferedImage menuBackdrop(int width, int height, BufferedImage kings) {
        var out = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        var g = graphics(out);
        g.scale(width / 570.0, height / 320.0);
        g.setColor(new Color(42, 67, 64));
        g.fillRect(0, 0, 570, 320);
        // The menu scroll used to repeat the sky. Extend the quiet water and sky at the far right.
        g.drawImage(kings.getSubimage(kings.getWidth() - 6, 0, 6, kings.getHeight()),
                    427, 0, 143, 320, null);
        g.drawImage(kings, 0, 0, 427, 320, null);
        g.setColor(new Color(27, 21, 18, 220));
        g.fillRoundRect(25, 239, 153, 20, 6, 6);
        g.setColor(new Color(217, 165, 91));
        g.drawRoundRect(25, 239, 153, 20, 6, 6);
        g.setColor(new Color(255, 225, 178));
        g.setFont(new Font("Serif", Font.BOLD, 7));
        String names = "ISABEL DE CASTILLA  ·  FERNANDO DE ARAGÓN";
        while (g.getFontMetrics().stringWidth(names) > 141) g.setFont(g.getFont().deriveFont(g.getFont().getSize2D() - .2f));
        g.drawString(names, 25 + (153 - g.getFontMetrics().stringWidth(names)) / 2, 252);
        g.dispose();
        return out;
    }

    private static BufferedImage floorHex(int width, int height, int color, boolean seat) {
        var out = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        var g = graphics(out);
        g.scale(width / 60.0, height / 77.0);
        var front = new Polygon(new int[]{30, 59, 59, 30, 1, 1}, new int[]{13, 28, 61, 76, 61, 28}, 6);
        var top = new Polygon(new int[]{30, 59, 59, 30, 1, 1}, new int[]{8, 23, 50, 65, 50, 23}, 6);
        Color paint = new Color(color);
        g.setColor(new Color(50, 26, 18));
        g.fillPolygon(front);
        g.setPaint(new GradientPaint(0, 10, paint.brighter(), 0, 65, paint));
        g.fillPolygon(top);
        g.setColor(new Color(230, 169, 95));
        g.setStroke(new BasicStroke(1.4f));
        g.drawPolygon(top);
        if (seat) {
            g.setColor(paint.darker());
            g.fillRoundRect(17, 20, 26, 29, 6, 6);
            g.setColor(paint.brighter());
            g.fillRoundRect(17, 20, 26, 17, 6, 6);
            g.setColor(new Color(212, 157, 88));
            g.fillOval(28, 25, 4, 4);
        }
        g.dispose();
        return out;
    }

    private static void putChamberBackdrop(Path images, BufferedImage palace, Path library) throws IOException {
        // Send one full-frame texture to the original backdrop quad and suppress the two water overlays.
        var full = new BufferedImage(1024, 1024, BufferedImage.TYPE_INT_ARGB);
        var g = graphics(full);
        g.drawImage(palace, 0, 1024, 1024, 0, 0, 0, palace.getWidth(), palace.getHeight(), null);
        g.dispose();
        ImageIO.write(full, "PNG", images.resolve("background_seabed.png").toFile());
        for (String name : new String[]{"background_water_01.png", "background_water_02.png"}) {
            Path path = images.resolve(name);
            var old = image(path);
            ImageIO.write(new BufferedImage(old.getWidth(), old.getHeight(), BufferedImage.TYPE_INT_ARGB),
                          "PNG", path.toFile());
        }

        editCode(library, new int[]{0xEC08A, 0xEC0AA, 0xEC0BE, 0xEC0D2},
                 new String[]{"dbf066ea", "dbf056ea", "dbf04cea", "dbf042ea"},
                 "7f20c005"); // movs r0,#127; lsls r0,r0,#23 -> 1.0f
        editCode(library, new int[]{0xEC018}, new String[]{"75850000"}, "011e0000"); // GL_REPLACE
        editCode(library, new int[]{0xEC4AC, 0xEC4D4}, new String[]{"0924", "0724"}, "ff24");
        editCode(library, new int[]{0xEC4B4, 0xEC4E0}, new String[]{"8c20", "dc20"}, "ff20");
        editCode(library, new int[]{0xEC4B8, 0xEC4E2}, new String[]{"a521", "ed21"}, "ff21");
    }

    private static void editCode(Path library, int[] offsets, String[] old, String replacement) throws IOException {
        byte[] data = Files.readAllBytes(library);
        byte[] unit = HexFormat.of().parseHex(replacement);
        for (int i = 0; i < offsets.length; i++) {
            int at = offsets[i];
            if (!Arrays.equals(Arrays.copyOfRange(data, at, at+unit.length), HexFormat.of().parseHex(old[i])))
                throw new IllegalArgumentException("Cambió el código original en " + Integer.toHexString(at));
            System.arraycopy(unit, 0, data, at, unit.length);
        }
        Files.write(library, data);
    }

    // Periodic waves let Cocos repeat and scroll each texture without a visible seam.
    private static void makeSea(Path file, int near, int far, int layer) throws IOException {
        var old = image(file);
        int width = old.getWidth(), height = old.getHeight();
        var out = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        double circle = 2 * Math.PI;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                double u = circle * x / width, v = circle * y / height;
                double caustic = Math.abs(Math.sin(3*u + 5*v + 0.9*Math.sin(4*v - u + layer)));
                double wave = 0.25 + 0.3 * (0.5 + 0.5*Math.cos(2*u - 3*v + layer));
                double crest = 0.44 * Math.pow(1 - caustic, 3);
                double mix = Math.min(1, wave + crest);
                int rgb = 0;
                for (int shift : new int[]{16, 8, 0}) {
                    int a = (near >> shift) & 255, b = (far >> shift) & 255;
                    rgb |= (int) Math.round(a*(1-mix) + b*mix) << shift;
                }
                int alpha = layer == 0 ? 255 : (int) (70 + mix * 70);
                out.setRGB(x, y, (alpha << 24) | rgb);
            }
        }
        ImageIO.write(out, "PNG", file.toFile());
    }

    private static void applyStartingBoard(Path library, String map) throws Exception {
        String[] rows = map.split(",");
        int[] lengths = {4, 5, 6, 5, 4};
        if (rows.length != lengths.length) throw new IllegalArgumentException("El tablero requiere cinco filas");
        for (int i = 0; i < rows.length; i++) {
            if (rows[i].length() != lengths[i] || !rows[i].matches("[1-3]+"))
                throw new IllegalArgumentException("Fila " + (i + 1) + " inválida. Usa niveles de 1 a 3.");
        }

        byte[] binary = Files.readAllBytes(library);
        byte[] original = Arrays.copyOfRange(binary, MAP_OFFSET, MAP_OFFSET + MAP_SIZE);
        var hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(original));
        if (!ORIGINAL_MAP_SHA.equals(hash))
            throw new IllegalArgumentException("El código original del tablero ha cambiado");

        // Thumb-1. Check a 24 x 12-byte TileSave vector, then write one height and two zero fields per tile.
        // The table starts 40 bytes after the entry point; the remainder of the old function is unreachable.
        int[] code = {0xB510,0x680A,0x684B,0x1A9B,0x2090,0x0040,0x4283,0xD109,0xA105,0x2400,
                      0x780B,0x3101,0x6013,0x6054,0x6094,0x320C,0x380C,0xD1F7,0xBD10,0x46C0};
        var thumb = ByteBuffer.wrap(binary).order(ByteOrder.LITTLE_ENDIAN);
        thumb.position(MAP_OFFSET);
        for (int instruction : code) thumb.putShort((short) instruction);
        for (String row : rows) for (int i = 0; i < row.length(); i++) thumb.put((byte) (row.charAt(i) - '0'));
        Files.write(library, binary);
    }

    private static void persistRocketCount(Path library) throws IOException {
        // Reuse an offline social-report block inside AchievementManager::onRocketsLaunched.
        // The existing count update jumps to a thunk that saves the profile, then resumes
        // the original achievement check. The regular entry point skips over the thunk.
        editCode(library, new int[]{0x11595C}, new String[]{"d1f738f92049051c6a46794403a8adf7"},
                "10e0faf7cbfafaf75ffefaf771fb33e0");
        editCode(library, new int[]{0x1159D0}, new String[]{"faf792fa"}, "c5e7c046");
    }

    private static void applyIdentity(Path apk, String island, String name, boolean campaign) throws IOException {
        Path manifest = apk.resolve("AndroidManifest.xml");
        String oldId = "package=\"com.hg.rocketislandfree.local\"";
        String xml = Files.readString(manifest);
        if (!xml.contains(oldId)) throw new IllegalArgumentException("No se reconoció el paquete de origen");
        String packageId = "com.hg.rocketislandfree.fantasy" + (campaign ? "spain" : "." + island);
        xml = xml.replace(oldId, "package=\"" + packageId + "\"");
        xml = xml.replaceFirst("(?s)\\s*<intent-filter>.*?</intent-filter>", "");
        if (campaign) {
            xml = xml.replace("android:exported=\"true\" android:hardwareAccelerated=\"true\"",
                    "android:exported=\"false\" android:hardwareAccelerated=\"true\"");
            StringBuilder games = new StringBuilder();
            for (String id : MAPS) {
                games.append("""
                        <activity android:name="com.hg.rocketislandfree.fantasy.Mapa_%s"
                            android:process=":mapa_%s" android:exported="false"
                            android:screenOrientation="landscape" android:hardwareAccelerated="true"
                            android:configChanges="locale|keyboard|keyboardHidden|orientation|screenLayout|uiMode|screenSize|smallestScreenSize"
                            android:theme="@style/MainActivityStyle"/>
                        """.formatted(id, id).indent(8));
            }
            xml = xml.replace("    </application>", games + "    </application>");
        }
        xml = xml.replace("    </application>", """
                <activity android:name="com.hg.rocketislandfree.fantasy.StoryActivity"
                    android:exported="true" android:screenOrientation="landscape"
                    android:theme="@android:style/Theme.Material.NoActionBar.Fullscreen">
                    <intent-filter>
                        <action android:name="android.intent.action.MAIN"/>
                        <category android:name="android.intent.category.LAUNCHER"/>
                    </intent-filter>
                </activity>
            </application>""".indent(4).stripTrailing());
        Files.writeString(manifest, xml);
        Path config = apk.resolve("apktool.yml");
        String yaml = Files.readString(config).replace("minSdkVersion: 8", "minSdkVersion: 21");
        if (campaign) yaml = yaml.replace("versionCode: 11", "versionCode: 12");
        Files.writeString(config, yaml);
        Path label = apk.resolve("res/values/strings.xml");
        String oldLabel = ">Rocket Island</string>";
        String strings = Files.readString(label);
        if (!strings.contains(oldLabel)) throw new IllegalArgumentException("No se reconoció el nombre de origen");
        Files.writeString(label, strings.replace(oldLabel, ">" + TITLE + (campaign ? "" : ": " + name) + "</string>"));

        for (String language : new String[]{"en", "de"}) {
            Path loc = apk.resolve("assets/l10n/" + language + ".strings");
            String values = Files.readString(loc);
            values = setLine(values, "T_APPNAME", TITLE);
            values = setLine(values, "T_MENU_MODUS_APOCALYPSE", "Cuenta atrás");
            values = setLine(values, "T_MENU_MODUS_CASUAL", "Planificación");
            values = setLine(values, "T_GAME_OVER", "Fin de la expedición");
            values = setLine(values, "T_GAME_HOW2PLAY_PAGE9_1", "Construye la cuarentena lunar.");
            values = setLine(values, "T_GAME_TOOLTIP_04", "Aquí llegan los cultivos a cuarentena lunar.");
            values = setLine(values, "T_GAME_TUTORIALTEXT_1", island.equals("congreso") ?
                    "Desliza sobre un escaño para elevarlo." : "Desliza sobre una casilla de hierba para elevarla.");
            values = setLine(values, "T_GAME_TUTORIALTEXT_2", "¡Primer combo! Los grupos largos dan más puntos.");
            values = setLine(values, "T_GAME_TUTORIALTEXT_3", "Eleva casillas y manda las judías a cuarentena lunar.");
            // The old engine overlays these labels. The redesigned pages already print their own headlines.
            for (int i = 1; i <= 4; i++) values = setLine(values, "T_GAME_NEWSPAPER_0" + i, " ");
            Files.writeString(loc, values);
        }
    }

    private static String setLine(String text, String key, String value) {
        var line = Pattern.compile("(?m)^\"" + Pattern.quote(key) + "\"[^\\r\\n]*");
        return line.matcher(text).replaceFirst(java.util.regex.Matcher.quoteReplacement(
                "\"" + key + "\" = \"" + value + "\";"));
    }

    private record Frame(int x, int y, int width, int height, boolean rotated) {}

    private static class Atlas {
        private final Path file;
        private BufferedImage sheet;
        private final Path xml;
        private final org.w3c.dom.Document description;
        private final org.w3c.dom.NodeList frames;
        private boolean layoutChanged;

        Atlas(Path folder, String basename) throws Exception {
            file = folder.resolve(basename + ".png");
            xml = folder.resolve(basename + ".xml");
            sheet = image(file);
            var factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            description = factory.newDocumentBuilder().parse(xml.toFile());
            frames = description.getElementsByTagName("sprite");
        }

        Frame frame(String name) {
            for (int i = 0; i < frames.getLength(); i++) {
                var node = (Element) frames.item(i);
                if (!name.equals(node.getAttribute("n"))) continue;
                boolean rotated = "y".equals(node.getAttribute("r"));
                return new Frame(number(node, "x"), number(node, "y"), number(node, rotated ? "h" : "w"),
                                 number(node, rotated ? "w" : "h"), rotated);
            }
            throw new IllegalArgumentException("El atlas no tiene el sprite " + name);
        }

        private int number(Element node, String attribute) {
            return Integer.parseInt(node.getAttribute(attribute));
        }

        void place(String name, BufferedImage asset, boolean bottom) {
            var b = frame(name);
            var slot = new BufferedImage(b.width, b.height, BufferedImage.TYPE_INT_ARGB);
            var g = graphics(slot);
            fit(g, asset, 0, 0, b.width, b.height, bottom);
            g.dispose();
            pack(b, slot);
        }

        void decorate(String name, BufferedImage asset, double x, double y, double width, double height, float alpha) {
            var b = frame(name);
            var slot = new BufferedImage(b.width, b.height, BufferedImage.TYPE_INT_ARGB);
            for (int row = 0; row < b.height; row++) {
                for (int col = 0; col < b.width; col++) {
                    int packedX = b.rotated ? b.height - 1 - row : col;
                    int packedY = b.rotated ? col : row;
                    slot.setRGB(col, row, sheet.getRGB(b.x + packedX, b.y + packedY));
                }
            }
            var g = graphics(slot);
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
            fit(g, asset, (int) (x*b.width), (int) (y*b.height), (int) (width*b.width),
                    (int) (height*b.height), true);
            g.dispose();
            pack(b, slot);
        }

        void hidePrefix(String prefix) {
            for (int i = 0; i < frames.getLength(); i++) {
                String name = ((Element) frames.item(i)).getAttribute("n");
                if (!name.startsWith(prefix)) continue;
                var b = frame(name);
                pack(b, new BufferedImage(b.width, b.height, BufferedImage.TYPE_INT_ARGB));
            }
        }

        void expandSky(BufferedImage sky) {
            int oldHeight = sheet.getHeight();
            var big = new BufferedImage(sheet.getWidth(), oldHeight * 2, BufferedImage.TYPE_INT_ARGB);
            var g = graphics(big);
            g.drawImage(sheet, 0, 0, null);
            g.dispose();
            sheet = big;
            description.getDocumentElement().setAttribute("height", Integer.toString(big.getHeight()));
            for (int i = 0; i < frames.getLength(); i++) {
                var node = (Element) frames.item(i);
                if (!"menu_sky_01.png".equals(node.getAttribute("n"))) continue;
                node.setAttribute("x", "0");
                node.setAttribute("y", Integer.toString(oldHeight));
                node.setAttribute("w", Integer.toString(sky.getHeight()));
                node.setAttribute("h", Integer.toString(sky.getWidth()));
                node.setAttribute("r", "y");
                pack(frame("menu_sky_01.png"), sky);
                layoutChanged = true;
                return;
            }
            throw new IllegalArgumentException("No se encontró el fondo del menú");
        }

        private void pack(Frame b, BufferedImage slot) {
            for (int y = 0; y < b.height; y++) {
                for (int x = 0; x < b.width; x++) {
                    int packedX = b.rotated ? b.height - 1 - y : x;
                    int packedY = b.rotated ? x : y;
                    sheet.setRGB(b.x + packedX, b.y + packedY, slot.getRGB(x, y));
                }
            }
        }

        void save() throws Exception {
            ImageIO.write(sheet, "PNG", file.toFile());
            if (layoutChanged) {
                var factory = javax.xml.transform.TransformerFactory.newInstance();
                factory.newTransformer().transform(new javax.xml.transform.dom.DOMSource(description),
                        new javax.xml.transform.stream.StreamResult(xml.toFile()));
            }
        }
    }
}
