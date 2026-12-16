package client;

import java.io.IOException;
import java.util.function.Consumer;

/** Thread qui écoute en permanence les messages du serveur. */
public class MessageReceiver extends Thread {
    private final ClientConnection connection;
    private final Consumer<String> onLine;
    private final Runnable onClose;

    public MessageReceiver(ClientConnection connection, Consumer<String> onLine, Runnable onClose) {
        super("MessageReceiver");
        this.connection = connection;
        this.onLine = onLine;
        this.onClose = onClose;
        setDaemon(true);
    }

    @Override
    public void run() {
        try {
            String line;
            while ((line = connection.readLine()) != null) {
                onLine.accept(line);
            }
        } catch (IOException ignored) {
            // connexion fermée
        } finally {
            onClose.run();
        }
    }
}