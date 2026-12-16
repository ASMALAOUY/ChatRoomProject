package client;

import javax.swing.SwingUtilities;
import java.io.IOException;
import java.util.function.Consumer;

/**
 * Les fenêtres envoient des commandes avec send() et reçoivent les réponses
 * du serveur via setListener(), toujours dans le thread Swing (EDT).
 */
public class ChatClient {
    private final ClientConnection connection;
    private volatile Consumer<String> listener;
    private volatile boolean closed = false;
    private String username;

    public ChatClient(String host, int port) {
        this.connection = new ClientConnection(host, port);
    }

    public void connect() throws IOException {
        connection.connect();
        new MessageReceiver(connection, this::dispatch, () -> {
            if (!closed) dispatch("DISCONNECTED|");
        }).start();
    }

    private void dispatch(String line) {
        SwingUtilities.invokeLater(() -> {
            Consumer<String> l = listener;
            if (l != null) l.accept(line);
        });
    }

    public void send(String message) { connection.send(message); }

    public void setListener(Consumer<String> listener) { this.listener = listener; }

    public boolean isConnected() { return !closed && connection.isConnected(); }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public void close() {
        closed = true;
        listener = null;
        connection.close();
    }
}