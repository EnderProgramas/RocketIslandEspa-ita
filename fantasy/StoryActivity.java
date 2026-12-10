package com.hg.rocketislandfree.fantasy;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

/** Campaign menu and illustrated introduction to each map. */
public final class StoryActivity extends Activity {
    private static final String ASSET = "fantasy/";
    private static final int CREAM = Color.rgb(255, 232, 194);
    private static final int GOLD = Color.rgb(196, 136, 66);
    private static final int HOME = 0, PAPER = 1, DIALOG = 2, MAPS = 3;
    private static final String CAMPAIGN_PACKAGE = "com.hg.rocketislandfree.fantasyspain";
    private final ArrayList<String[]> maps = new ArrayList<>();
    private final ArrayList<String[]> papers = new ArrayList<>();
    private final ArrayList<String[]> dialogue = new ArrayList<>();
    private int screen;
    private int index;
    private int selected;
    private boolean freePlay;
    private boolean resumed;
    private boolean loading;
    private MediaPlayer music;

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        immerse();
        screen = saved == null ? HOME : saved.getInt("screen");
        index = saved == null ? 0 : saved.getInt("index");
        selected = saved == null ? 0 : saved.getInt("selected");
        freePlay = saved != null && saved.getBoolean("freePlay");
        try {
            if (isCampaign()) read("mapas.txt", maps, 2);
            else maps.add(new String[]{getPackageName().substring(getPackageName().lastIndexOf('.') + 1), ""});
            if (maps.isEmpty()) throw new IOException("Lista de mapas vacía");
            if (screen == PAPER || screen == DIALOG) readStory();
        } catch (IOException ex) {
            android.util.Log.e("FantasyStory", "No se pudo leer el prólogo", ex);
            android.widget.Toast.makeText(this, "No se pudieron abrir los mapas", android.widget.Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        show();
    }

    private boolean isCampaign() {
        return CAMPAIGN_PACKAGE.equals(getPackageName());
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) immerse();
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        if (screen == MAPS && !maps.isEmpty()) show();
        syncMusic();
    }

    private void syncMusic() {
        if (!resumed || screen != HOME) {
            stopMusic();
            return;
        }
        if (music != null) return;
        try (android.content.res.AssetFileDescriptor audio = getAssets().openFd(ASSET + "himno.ogg")) {
            music = new MediaPlayer();
            music.setDataSource(audio.getFileDescriptor(), audio.getStartOffset(), audio.getLength());
            music.setLooping(true);
            music.setVolume(.55f, .55f);
            music.prepare();
            music.start();
        } catch (IOException | IllegalStateException ex) {
            stopMusic();
            android.util.Log.w("FantasyStory", "No se pudo abrir el himno", ex);
        }
    }

    @Override protected void onPause() {
        resumed = false;
        stopMusic();
        super.onPause();
    }

    private void stopMusic() {
        if (music == null) return;
        music.release();
        music = null;
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putInt("screen", screen);
        out.putInt("index", index);
        out.putInt("selected", selected);
        out.putBoolean("freePlay", freePlay);
        super.onSaveInstanceState(out);
    }

    @Override public void onBackPressed() {
        if (loading) return;
        if (screen == HOME) super.onBackPressed();
        else previous();
    }

    private void immerse() {
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    private void read(String file, ArrayList<String[]> target, int columns) throws IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                getAssets().open(ASSET + file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] fields = line.split("\\|", columns);
                if (fields.length != columns) throw new IOException("Línea incompleta en " + file);
                target.add(fields);
            }
        }
    }

    private void readStory() throws IOException {
        papers.clear();
        dialogue.clear();
        read(mapAsset("portadas.txt"), papers, 2);
        read(mapAsset("dialogos.txt"), dialogue, 3);
        if (papers.isEmpty() || dialogue.isEmpty()) throw new IOException("Guion vacío");
    }

    private String mapAsset(String file) {
        return isCampaign() && selected > 0 ? maps.get(selected)[0] + "/" + file : file;
    }

    private void show() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.rgb(36, 26, 22));
        boolean menu = screen == HOME || screen == MAPS;
        ImageView backdrop = photo(menu ? "reyes.jpg" : mapAsset("escenario.jpg"));
        backdrop.setScaleType(ImageView.ScaleType.CENTER_CROP);
        root.addView(backdrop, new FrameLayout.LayoutParams(-1, -1));
        View shade = new View(this);
        shade.setBackgroundColor(Color.argb(menu ? 20 : 83, 21, 16, 12));
        root.addView(shade, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout layout = new LinearLayout(this);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        int margin = dp(screen == HOME ? 22 : 16);
        layout.setPadding(margin, margin, margin, margin);
        root.addView(layout, new FrameLayout.LayoutParams(-1, -1));
        if (screen == HOME) home(layout);
        else if (screen == MAPS) mapMenu(layout);
        else if (screen == PAPER) paper(layout);
        else conversation(layout);
        setContentView(root);
        syncMusic();
    }

    private void home(LinearLayout row) {
        LinearLayout left = vertical();
        left.setGravity(Gravity.BOTTOM);
        TextView byline = text("Isabel de Castilla   ·   Fernando de Aragón", 14, true);
        byline.setPadding(dp(8), dp(7), dp(8), dp(7));
        byline.setBackground(panel());
        left.addView(byline, new LinearLayout.LayoutParams(-2, -2));
        row.addView(left, new LinearLayout.LayoutParams(0, -1, 1f));

        LinearLayout right = vertical();
        right.setGravity(Gravity.CENTER);
        ImageView logo = photo("titulo.png");
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        logo.setContentDescription("Rocket Island Fantasy Spain");
        right.addView(logo, new LinearLayout.LayoutParams(-1, dp(130)));
        Button story = button(isCampaign() ? "Campaña" : "Leer la Gaceta");
        story.setOnClickListener(v -> {
            if (isCampaign()) openMaps(false);
            else openStory(0);
        });
        right.addView(story, new LinearLayout.LayoutParams(dp(190), dp(52)));
        Button game = button(isCampaign() ? "Juego libre" : "Ir al juego");
        game.setOnClickListener(v -> {
            if (isCampaign()) openMaps(true);
            else play();
        });
        right.addView(game, new LinearLayout.LayoutParams(dp(190), dp(52)));
        row.addView(right, new LinearLayout.LayoutParams(0, -1, 1f));
    }

    private void openMaps(boolean free) {
        freePlay = free;
        screen = MAPS;
        show();
    }

    private void mapMenu(LinearLayout row) {
        row.addView(new View(this), new LinearLayout.LayoutParams(0, -1, .75f));
        LinearLayout box = vertical();
        box.setPadding(dp(12), dp(10), dp(12), dp(5));
        box.setBackground(panel());
        box.addView(text(freePlay ? "Juego libre" : "Campaña", 25, true));
        if (!freePlay) box.addView(text("Lanza un cohete en cada mapa y vuelve aquí para avanzar.", 14, false));
        ScrollView scroll = new ScrollView(this);
        LinearLayout list = vertical();
        boolean unlocked = true;
        for (int i = 0; i < maps.size(); i++) {
            final int chapter = i;
            String[] map = maps.get(i);
            boolean completed = EngineBridge.rocketsLaunched(this, map[0]) > 0;
            String label = map[1];
            if (!freePlay && unlocked && completed) label += "  ·  completado";
            if (!freePlay && !unlocked) label += "  ·  bloqueado";
            Button entry = button(label);
            entry.setEnabled(freePlay || unlocked);
            entry.setAlpha(entry.isEnabled() ? 1f : .55f);
            entry.setOnClickListener(v -> {
                if (freePlay) {
                    selected = chapter;
                    play();
                } else openStory(chapter);
            });
            list.addView(entry, new LinearLayout.LayoutParams(-1, dp(45)));
            unlocked = unlocked && completed;
        }
        scroll.addView(list);
        box.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        Button back = button("Menú principal");
        back.setOnClickListener(v -> { screen = HOME; show(); });
        box.addView(back, new LinearLayout.LayoutParams(dp(146), dp(43)));
        row.addView(box, new LinearLayout.LayoutParams(0, -1, 1.25f));
    }

    private void openStory(int chapter) {
        selected = chapter;
        try {
            readStory();
            screen = PAPER;
            index = 0;
            show();
        } catch (IOException ex) {
            android.util.Log.e("FantasyStory", "No se pudo leer el capítulo", ex);
            android.widget.Toast.makeText(this, "No se pudo abrir el capítulo", android.widget.Toast.LENGTH_LONG).show();
        }
    }

    private void paper(LinearLayout row) {
        String[] page = papers.get(index);
        ImageView art = photo(mapAsset("portada-" + (index + 1) + ".jpg"));
        art.setScaleType(ImageView.ScaleType.FIT_CENTER);
        row.addView(art, new LinearLayout.LayoutParams(0, -1, 1f));
        String year = maps.get(selected)[0].equals("congreso") ? "2026 ALTERNATIVO" : "1492 ALTERNATIVO";
        addPanel(row, "LA GACETA DEL VAPOR  ·  " + year + "   " + (index + 1) + " / " + papers.size(),
                 page[0], page[1], "Siguiente");
    }

    private void conversation(LinearLayout row) {
        String[] line = dialogue.get(index);
        ImageView portrait = photo("retrato-" + line[0] + ".png");
        portrait.setScaleType(ImageView.ScaleType.FIT_END);
        portrait.setContentDescription(line[1]);
        row.addView(portrait, new LinearLayout.LayoutParams(0, -1, .65f));
        addPanel(row, "ANTES DE LA PARTIDA    " + (index + 1) + " / " + dialogue.size(),
                 line[1] + ":", line[2], index == dialogue.size() - 1 ? "Jugar" : "Siguiente");
    }

    private void addPanel(LinearLayout row, String caption, String header, String body, String nextLabel) {
        LinearLayout box = vertical();
        box.setPadding(dp(16), dp(14), dp(16), dp(10));
        box.setBackground(panel());
        TextView eyebrow = text(caption, 11, true);
        eyebrow.setTextColor(GOLD);
        box.addView(eyebrow);
        TextView title = text(header, 24, true);
        title.setPadding(0, dp(7), 0, dp(5));
        box.addView(title);
        ScrollView scroller = new ScrollView(this);
        TextView prose = text(body, 18, false);
        prose.setLineSpacing(dp(2), 1.05f);
        scroller.addView(prose);
        box.addView(scroller, new LinearLayout.LayoutParams(-1, 0, 1f));
        LinearLayout controls = new LinearLayout(this);
        controls.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        Button back = button("Anterior");
        back.setOnClickListener(v -> previous());
        controls.addView(back);
        Button next = button(nextLabel);
        next.setOnClickListener(v -> advance());
        controls.addView(next);
        box.addView(controls);
        LinearLayout.LayoutParams panel = new LinearLayout.LayoutParams(0, -1, 1.12f);
        panel.setMargins(dp(8), dp(8), 0, dp(8));
        row.addView(box, panel);
    }

    private void advance() {
        if (screen == PAPER && ++index == papers.size()) { screen = DIALOG; index = 0; }
        else if (screen == DIALOG && ++index == dialogue.size()) { play(); return; }
        show();
    }

    private void previous() {
        if (index > 0) index--;
        else if (screen == DIALOG) { screen = PAPER; index = papers.size() - 1; }
        else if (screen == PAPER && isCampaign()) screen = MAPS;
        else screen = HOME;
        show();
    }

    private void play() {
        if (!isCampaign()) {
            startActivity(new Intent().setClassName(getPackageName(), "com.hg.android.cocos2dx.hgext.Main"));
            finish();
            return;
        }
        if (loading) return;
        loading = true;
        String id = maps.get(selected)[0];
        android.app.Dialog preparing = new android.app.AlertDialog.Builder(this)
                .setMessage("Abriendo " + maps.get(selected)[1] + "…").setCancelable(false).show();
        new Thread(() -> {
            IOException error = null;
            try {
                EngineBridge.prepareAssets(this, id, getPackageCodePath());
            } catch (IOException e) {
                error = e;
            }
            final IOException failure = error;
            runOnUiThread(() -> {
                loading = false;
                if (isFinishing() || isDestroyed()) return;
                preparing.dismiss();
                if (failure != null) {
                    android.util.Log.e("FantasyStory", "No se pudo preparar el mapa " + id, failure);
                    if (screen == DIALOG) index = dialogue.size() - 1;
                    new android.app.AlertDialog.Builder(this).setMessage("No se pudo abrir el mapa.")
                            .setPositiveButton("Aceptar", null).show();
                    return;
                }
                screen = MAPS;
                index = 0;
                startActivity(new Intent().setClassName(getPackageName(),
                        "com.hg.rocketislandfree.fantasy.Mapa_" + id));
            });
        }, "preparar-mapa").start();
    }

    private ImageView photo(String filename) {
        ImageView view = new ImageView(this);
        try (java.io.InputStream stream = getAssets().open(ASSET + filename)) {
            view.setImageDrawable(Drawable.createFromStream(stream, filename));
        } catch (IOException ex) {
            android.util.Log.w("FantasyStory", filename, ex);
        }
        return view;
    }

    private GradientDrawable panel() {
        GradientDrawable plate = new GradientDrawable();
        plate.setColor(Color.argb(242, 40, 26, 21));
        plate.setStroke(dp(1), GOLD);
        plate.setCornerRadius(dp(12));
        return plate;
    }

    private LinearLayout vertical() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private TextView text(String value, int size, boolean bold) {
        TextView label = new TextView(this);
        label.setText(value);
        label.setTextColor(CREAM);
        label.setTextSize(size);
        label.setTypeface(Typeface.SERIF, bold ? Typeface.BOLD : Typeface.NORMAL);
        return label;
    }

    private Button button(String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextColor(CREAM);
        button.setAllCaps(false);
        android.graphics.drawable.StateListDrawable states = new android.graphics.drawable.StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed}, buttonPlate(0xff8c5630));
        states.addState(new int[0], buttonPlate(0xff513523));
        button.setBackground(new android.graphics.drawable.InsetDrawable(states, dp(4), dp(5), dp(4), dp(5)));
        return button;
    }

    private GradientDrawable buttonPlate(int color) {
        GradientDrawable plate = new GradientDrawable();
        plate.setColor(color);
        plate.setStroke(dp(1), GOLD);
        plate.setCornerRadius(dp(6));
        return plate;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
