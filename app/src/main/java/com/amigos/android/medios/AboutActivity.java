package com.amigos.android.medios;

import android.content.Intent;
import android.os.Bundle;
import android.text.method.LinkMovementMethod;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;

/** Shows the version, the credits and the licences. CREDITS.md has more details. */
public class AboutActivity extends AppCompatActivity {
    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_about);
        SystemBarInsets.applyAsPadding(findViewById(android.R.id.content));
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);

        ((TextView) findViewById(R.id.version)).setText(
                getString(R.string.about_version, BuildConfig.VERSION_NAME));
        makeLinksWork(findViewById(R.id.aboutTexts));
        openOnClick(R.id.licence_medios, R.string.licence_medios, LicenceActivity.MEDIOS);
        openOnClick(R.id.licence_libraries, R.string.licence_libraries, LicenceActivity.LIBRARIES);
    }

    private static void makeLinksWork(ViewGroup texts) {
        for (int i = 0; i < texts.getChildCount(); i++) {
            View view = texts.getChildAt(i);
            if (view instanceof TextView && !(view instanceof Button)
                    && ((TextView) view).getUrls().length > 0) {
                ((TextView) view).setMovementMethod(LinkMovementMethod.getInstance());
            }
        }
    }

    private void openOnClick(int button, @StringRes int title, String file) {
        findViewById(button).setOnClickListener(v -> startActivity(
                new Intent(this, LicenceActivity.class)
                        .putExtra(LicenceActivity.EXTRA_TITLE, title)
                        .putExtra(LicenceActivity.EXTRA_FILE, file)));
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
