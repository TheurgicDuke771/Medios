package com.amigos.android.medios;

import android.content.Context;
import android.os.Bundle;
import android.view.MenuItem;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;

/** Shows a licence. The build copies the files from the project into the app, see build.gradle. */
public class LicenceActivity extends AppCompatActivity {
    static final String EXTRA_TITLE = "title";
    static final String EXTRA_FILE = "file";
    static final String MEDIOS = "LICENSE";
    static final String LIBRARIES = "THIRD_PARTY_LICENSES.md";

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_licence);
        SystemBarInsets.applyAsPadding(findViewById(android.R.id.content));
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        setTitle(getIntent().getIntExtra(EXTRA_TITLE, R.string.about_licences_title));
        try {
            ((TextView) findViewById(R.id.licence)).setText(
                    toPlainText(read(this, getIntent().getStringExtra(EXTRA_FILE))));
        } catch (IOException e) {
            throw new IllegalStateException("The licence is missing in the app", e);
        }
    }

    static String read(Context context, String file) throws IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                context.getAssets().open(file), StandardCharsets.UTF_8))) {
            return reader.lines().collect(Collectors.joining("\n"));
        }
    }

    /** Removes Markdown, and the line breaks inside paragraphs, as they don't fit a phone. */
    static String toPlainText(String text) {
        return text
                .replaceAll("(?m)^(```|#+ )", "")
                .replaceAll("\\[([^\\]\n]*)]\\([^)\n]*\\)", "$1")
                .replaceAll("(?<=\\S) *\n *(?=\\S)(?!- |--|\\(?\\w{1,2}[.)] |Copyright )", " ")
                .replaceAll("(?m)^ +", "")
                .replaceAll("\n{3,}", "\n\n")
                .trim();
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
