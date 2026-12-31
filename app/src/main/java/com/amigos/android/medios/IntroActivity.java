package com.amigos.android.medios;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;

/**
 * Created by Arijit on 07-07-2017.
 */

public class IntroActivity extends AppCompatActivity {
    private static final int PERMISSION_SLIDE = 1;

    private static final int LAST_SLIDE = 2;

    private static final Slide WELCOME = new Slide(
            R.color.intro_welcome_background, R.color.intro_welcome_button_text,
            R.drawable.intro_album, R.string.intro_welcome_title,
            R.string.intro_welcome_description, R.string.intro_welcome_button);
    private static final Slide PERMISSION = new Slide(
            R.color.intro_permission_background, R.color.intro_permission_button_text,
            R.drawable.intro_players, R.string.intro_permission_title,
            R.string.intro_permission_description, R.string.intro_permission_button);
    private static final Slide GRANTED = new Slide(
            R.color.intro_granted_background, R.color.intro_granted_button_text,
            R.drawable.intro_access_granted, R.string.intro_granted_title,
            R.string.intro_granted_description, R.string.intro_granted_button);
    private static final Slide DENIED = new Slide(
            R.color.intro_denied_background, R.color.intro_denied_button_text,
            R.drawable.intro_access_denied, R.string.intro_denied_title,
            R.string.intro_denied_description, R.string.intro_denied_button);

    private final SlideAdapter adapter = new SlideAdapter();
    private ViewPager2 pager;
    private boolean accessGranted;

    private final ActivityResultLauncher<String> permissionRequest = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                updateLastSlide();
                // MainActivity asks again if the permission was denied
                showNextSlide();
            });

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);

        accessGranted = AudioPermission.isGranted(this);
        pager = new ViewPager2(this);
        pager.setId(R.id.introPager);
        pager.setAdapter(adapter);
        setContentView(pager);

        final OnBackPressedCallback previousSlide = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                pager.setCurrentItem(pager.getCurrentItem() - 1);
            }
        };
        getOnBackPressedDispatcher().addCallback(this, previousSlide);
        pager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                previousSlide.setEnabled(position > 0);
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Access can also be changed in the system settings
        updateLastSlide();
    }

    private void updateLastSlide() {
        boolean granted = AudioPermission.isGranted(this);
        if (granted != accessGranted) {
            accessGranted = granted;
            adapter.notifyItemChanged(LAST_SLIDE);
        }
    }

    private Slide getSlide(int position) {
        if (position == LAST_SLIDE) {
            return accessGranted ? GRANTED : DENIED;
        }
        return position == PERMISSION_SLIDE ? PERMISSION : WELCOME;
    }

    private void onSlideButtonClick(int position) {
        if (position == LAST_SLIDE) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
        } else if (position == PERMISSION_SLIDE) {
            permissionRequest.launch(AudioPermission.NAME);
        } else {
            showNextSlide();
        }
    }

    private void showNextSlide() {
        pager.setCurrentItem(pager.getCurrentItem() + 1);
    }

    private static class Slide {
        @ColorRes final int background, buttonText;
        @DrawableRes final int image;
        @StringRes final int title, description, button;

        Slide(int background, int buttonText, int image, int title, int description, int button) {
            this.background = background;
            this.buttonText = buttonText;
            this.image = image;
            this.title = title;
            this.description = description;
            this.button = button;
        }
    }

    private static class SlideHolder extends RecyclerView.ViewHolder {
        final ImageView image;
        final TextView title, description;
        final Button button;

        SlideHolder(View view) {
            super(view);
            image = view.findViewById(R.id.slideImage);
            title = view.findViewById(R.id.slideTitle);
            description = view.findViewById(R.id.slideDescription);
            button = view.findViewById(R.id.slideButton);
        }
    }

    private class SlideAdapter extends RecyclerView.Adapter<SlideHolder> {
        @NonNull
        @Override
        public SlideHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.intro_slide, parent, false);
            SystemBarInsets.applyAsPadding(view);
            return new SlideHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull SlideHolder holder, int position) {
            Slide slide = getSlide(position);
            holder.itemView.setBackgroundResource(slide.background);
            holder.image.setImageResource(slide.image);
            holder.title.setText(slide.title);
            holder.description.setText(slide.description);
            holder.button.setText(slide.button);
            holder.button.setTextColor(ContextCompat.getColor(IntroActivity.this, slide.buttonText));
            holder.button.setOnClickListener(v -> onSlideButtonClick(holder.getBindingAdapterPosition()));
        }

        @Override
        public int getItemCount() {
            return LAST_SLIDE + 1;
        }
    }
}
