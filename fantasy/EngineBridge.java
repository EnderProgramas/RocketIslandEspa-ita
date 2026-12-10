package com.hg.rocketislandfree.fantasy;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;
import java.util.zip.InflaterInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/** Connects each legacy engine process to its own maps and save files. */
public final class EngineBridge {
    private static final String FIRST_MAP = "puerto";
    private static String activeMap = FIRST_MAP;

    private EngineBridge() {}

    public static String select(Activity activity) {
        activeMap = activity.getClass().getSimpleName().substring("Mapa_".length());
        File dir = mapSaveDir(activity, activeMap);
        if (!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory())
            throw new IllegalStateException("No se pudo crear la carpeta de partida");
        return FIRST_MAP.equals(activeMap) ? "main" : "main_" + activeMap;
    }

    public static String assetPath(Context context, String sourceApk) {
        try {
            return prepareAssets(context, activeMap, sourceApk);
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo abrir el mapa " + activeMap, e);
        }
    }

    static String prepareAssets(Context context, String id, String sourceApk) throws IOException {
        if (FIRST_MAP.equals(id)) return sourceApk;
        try (ZipFile base = new ZipFile(sourceApk)) {
            ZipEntry packed = base.getEntry("assets/fantasy/mapas/" + id + ".zip");
            if (packed == null) throw new IOException("Faltan los recursos de " + id);
            // This version of Cocos recognizes an Android resource archive by its .apk suffix.
            File target = new File(context.getCacheDir(), "mapa-" + id + "-" + packed.getCrc() + "-"
                    + new File(sourceApk).lastModified() + ".apk");
            if (target.isFile()) return target.getPath();
            File changes = File.createTempFile("mapa-cambios-", ".zip", context.getCacheDir());
            File staging = File.createTempFile("mapa-preparado-", ".zip", context.getCacheDir());
            byte[] buffer = new byte[48 * 1024];
            try {
                try (InputStream data = base.getInputStream(packed); FileOutputStream out = new FileOutputStream(changes)) {
                    transfer(data, out, buffer);
                }
                try (ZipFile patch = new ZipFile(changes);
                     ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(staging))) {
                    Enumeration<? extends ZipEntry> entries = base.entries();
                    while (entries.hasMoreElements()) {
                        ZipEntry entry = entries.nextElement();
                        String name = entry.getName();
                        if (entry.isDirectory() || !name.startsWith("assets/") || name.startsWith("assets/fantasy/"))
                            continue;
                        ZipEntry edited = patch.getEntry(name);
                        if (edited == null) addEntry(base, entry, zip, buffer);
                        else addEntry(patch, edited, zip, buffer);
                    }
                }
                if (!staging.renameTo(target) && !target.isFile())
                    throw new IOException("No se pudieron guardar los recursos de " + id);
                File[] previous = context.getCacheDir().listFiles(
                        (dir, name) -> name.startsWith("mapa-" + id + "-") && !name.equals(target.getName()));
                if (previous != null) for (File old : previous) old.delete();
            } finally {
                changes.delete();
                staging.delete();
            }
            return target.getPath();
        }
    }

    private static void addEntry(ZipFile source, ZipEntry entry, ZipOutputStream zip, byte[] buffer) throws IOException {
        ZipEntry mapped = new ZipEntry(entry.getName());
        mapped.setMethod(ZipEntry.STORED);
        mapped.setCrc(entry.getCrc());
        mapped.setSize(entry.getSize());
        zip.putNextEntry(mapped);
        try (InputStream data = source.getInputStream(entry)) {
            transfer(data, zip, buffer);
        }
        zip.closeEntry();
    }

    private static void transfer(InputStream input, java.io.OutputStream output, byte[] buffer) throws IOException {
        int count;
        while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
    }

    private static File mapSaveDir(Context context, String map) {
        return new File(context.getFilesDir(), "mapa-" + map);
    }

    public static String savePackage(String packageId) {
        // CCFileUtils constructs its save path as /data/data/ + this value + /.
        return packageId + "/files/mapa-" + activeMap;
    }

    static int rocketsLaunched(Context context, String map) {
        File profile = new File(mapSaveDir(context, map), "savegames/profile");
        if (!profile.isFile()) return 0;
        // The legacy engine stores textual profile properties in a compressed HGSV chunk.
        try (FileInputStream file = new FileInputStream(profile)) {
            if (file.read() != 'H' || file.read() != 'G' || file.read() != 'S' || file.read() != 'V'
                    || file.skip(9) != 9) return 0;
            try (BufferedReader properties = new BufferedReader(new InputStreamReader(
                    new InflaterInputStream(file), StandardCharsets.UTF_8))) {
                String line;
                while ((line = properties.readLine()) != null) {
                    int split = line.indexOf('=');
                    if (split > 0 && line.substring(0, split).trim().equals("achRockets"))
                        return Integer.parseInt(line.substring(split + 1).trim());
                }
            }
        } catch (IOException | NumberFormatException e) {
            android.util.Log.w("FantasyStory", "Perfil de " + map + " temporalmente indisponible", e);
        }
        return 0;
    }

    public static void attachGame(Activity activity, View game) {
        if (game.getParent() instanceof ViewGroup) ((ViewGroup) game.getParent()).removeView(game);
        FrameLayout layout = new FrameLayout(activity);
        layout.addView(game, new FrameLayout.LayoutParams(-1, -1));
        Button maps = new Button(activity);
        maps.setText("Mapas");
        maps.setAllCaps(false);
        maps.setTextColor(0xffffe8c2);
        maps.setTextSize(13);
        android.graphics.drawable.GradientDrawable plate = new android.graphics.drawable.GradientDrawable();
        plate.setColor(0xec39271d);
        plate.setCornerRadius(8);
        plate.setStroke(1, 0xffc48842);
        maps.setBackground(plate);
        FrameLayout.LayoutParams placement = new FrameLayout.LayoutParams(dp(activity, 64), dp(activity, 30),
                Gravity.BOTTOM | Gravity.RIGHT);
        placement.setMargins(0, 0, dp(activity, 74), dp(activity, 10));
        layout.addView(maps, placement);
        maps.setOnClickListener(v -> new AlertDialog.Builder(activity)
                .setTitle("Volver a mapas")
                .setNegativeButton("Seguir jugando", null)
                .setPositiveButton("Volver", (dialog, which) -> activity.finish())
                .show());
        activity.setContentView(layout);
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
