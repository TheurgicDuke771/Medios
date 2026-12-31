package com.amigos.android.medios;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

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
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;

/**
 * Created by Arijit on 07-07-2017.
 */

public class IntroActivity extends AppCompatActivity {
    private static final int PERMISSION_SLIDE = 1;

    private static final Slide[] SLIDES = {
            new Slide(R.color.first_slide_background, R.drawable.first_slide_image,
                    R.string.intro_welcome_title, R.string.intro_welcome_description,
                    R.string.intro_welcome_button),
            new Slide(R.color.second_slide_background, R.drawable.img_equipment,
                    R.string.intro_permission_title, R.string.intro_permission_description,
                    R.string.intro_permission_button),
            new Slide(R.color.third_slide_background, 0,
                    R.string.intro_done_title, R.string.intro_done_description,
                    R.string.intro_done_button),
    };

    private ViewPager2 pager;

    private final ActivityResultLauncher<String> permissionRequest = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    showMessage(R.string.intro_permission_message);
                }
                // MainActivity asks again if the permission was denied
                showNextSlide();
            });

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);

        pager = new ViewPager2(this);
        pager.setId(R.id.introPager);
        pager.setAdapter(new SlideAdapter());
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

    private void onSlideButtonClick(int position) {
        if (position == SLIDES.length - 1) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
        } else if (position == PERMISSION_SLIDE) {
            permissionRequest.launch(AudioPermission.NAME);
        } else {
            showMessage(R.string.intro_welcome_message);
            showNextSlide();
        }
    }

    private void showNextSlide() {
        pager.setCurrentItem(pager.getCurrentItem() + 1);
    }

    private void showMessage(@StringRes int message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private static class Slide {
        @ColorRes final int background;
        @DrawableRes final int image;
        @StringRes final int title, description, button;

        Slide(int background, int image, int title, int description, int button) {
            this.background = background;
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
            Slide slide = SLIDES[position];
            holder.itemView.setBackgroundResource(slide.background);
            holder.image.setImageResource(slide.image);
            holder.title.setText(slide.title);
            holder.description.setText(slide.description);
            holder.button.setText(slide.button);
            holder.button.setOnClickListener(v -> onSlideButtonClick(holder.getBindingAdapterPosition()));
        }

        @Override
        public int getItemCount() {
            return SLIDES.length;
        }
    }
}
