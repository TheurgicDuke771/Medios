package com.amigos.android.medios;

import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

/** Signs in to an Emby server. {@link MainActivity} then adds its songs to the song list. */
public class ServerActivity extends AppCompatActivity {
    private ServerViewModel viewModel;
    private EditText address, userName, password;

    // Without the permission, servers on the internet still work
    private final ActivityResultLauncher<String> permissionRequest = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> signIn());

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_server);
        SystemBarInsets.applyAsPadding(findViewById(android.R.id.content));
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);

        address = findViewById(R.id.serverAddress);
        userName = findViewById(R.id.serverUser);
        password = findViewById(R.id.serverPassword);
        password.setOnEditorActionListener((view, action, event) -> {
            onSignInClick();
            return true;
        });
        findViewById(R.id.signIn).setOnClickListener(v -> onSignInClick());
        findViewById(R.id.signOut).setOnClickListener(v -> viewModel.signOut());

        viewModel = new ViewModelProvider(this).get(ServerViewModel.class);
        viewModel.getState().observe(this, this::show);
    }

    private void show(ServerViewModel.State state) {
        boolean signedIn = state.server != null;
        findViewById(R.id.signInForm).setVisibility(signedIn ? View.GONE : View.VISIBLE);
        findViewById(R.id.signedIn).setVisibility(signedIn ? View.VISIBLE : View.GONE);
        if (signedIn) {
            password.setText(null);
            ((TextView) findViewById(R.id.serverDescription)).setText(getString(
                    R.string.server_signed_in, state.server.name, state.server.userName));
        }
        findViewById(R.id.signIn).setEnabled(!state.connecting);
        findViewById(R.id.connecting).setVisibility(state.connecting ? View.VISIBLE : View.GONE);
        TextView error = findViewById(R.id.serverError);
        error.setVisibility(state.error == 0 ? View.GONE : View.VISIBLE);
        if (state.error != 0) {
            error.setText(state.error);
        }
    }

    private void onSignInClick() {
        if (viewModel.getState().getValue().connecting) {
            return;
        }
        if (isEmpty(address) || isEmpty(userName)) {
            return;
        }
        if (LocalNetworkPermission.isGranted(this)) {
            signIn();
        } else {
            permissionRequest.launch(LocalNetworkPermission.NAME);
        }
    }

    private boolean isEmpty(EditText field) {
        boolean empty = field.getText().toString().trim().isEmpty();
        field.setError(empty ? getString(R.string.server_required) : null);
        return empty;
    }

    private void signIn() {
        viewModel.signIn(address.getText().toString(), userName.getText().toString().trim(),
                password.getText().toString());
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
