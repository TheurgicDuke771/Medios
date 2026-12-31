package com.amigos.android.medios;

import android.app.Application;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Signs in to and out of the server, on a background thread. */
public class ServerViewModel extends AndroidViewModel {
    static class State {
        /** Null if not signed in. */
        @Nullable final EmbyServer server;
        final boolean connecting;
        /** 0 if there is no error. */
        @StringRes final int error;

        State(@Nullable EmbyServer server, boolean connecting, int error) {
            this.server = server;
            this.connecting = connecting;
            this.error = error;
        }
    }

    private final MutableLiveData<State> state = new MutableLiveData<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public ServerViewModel(@NonNull Application application) {
        super(application);
        state.setValue(new State(EmbyServer.load(application), false, 0));
    }

    LiveData<State> getState() {
        return state;
    }

    void signIn(String address, String userName, String password) {
        state.setValue(new State(null, true, 0));
        executor.execute(() -> {
            try {
                EmbyServer server = new EmbyClient(getApplication())
                        .signIn(address, userName, password);
                EmbyServer.save(getApplication(), server);
                state.postValue(new State(server, false, 0));
            } catch (EmbyClient.WrongLoginException e) {
                state.postValue(new State(null, false, R.string.server_wrong_login));
            } catch (ServerAddress.InsecureException e) {
                state.postValue(new State(null, false, R.string.server_insecure));
            } catch (IOException e) {
                state.postValue(new State(null, false, LocalNetworkPermission.isGranted(
                        getApplication()) ? R.string.server_not_found
                        : R.string.server_no_permission));
            }
        });
    }

    void signOut() {
        EmbyServer server = EmbyServer.load(getApplication());
        EmbyServer.save(getApplication(), null);
        state.setValue(new State(null, false, 0));
        executor.execute(() -> {
            try {
                new EmbyClient(getApplication()).signOut(server);
            } catch (IOException e) {
                // The phone has forgotten the token, which is what matters most
                Log.w(ServerViewModel.class.getSimpleName(), "Could not tell server", e);
            }
        });
    }

    @Override
    protected void onCleared() {
        executor.shutdown();
    }
}
