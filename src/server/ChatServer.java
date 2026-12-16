package server;

import database.DatabaseConnection;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Point d'entrée du SERVEUR : à lancer en premier. */
public class ChatServer {

    public static final int PORT = 5000;

    public static void main(String[] args) {
        if (!DatabaseConnection.testConnection()) {
            System.err.println("Impossible de se connecter à MySQL. Vérifiez DatabaseConnection.java");
            return;
        }
        ClientManager clientManager = new ClientManager();
        RoomManager roomManager = new RoomManager();
        ExecutorService pool = Executors.newCachedThreadPool();   // 1 thread par client

        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            System.out.println("Serveur démarré sur le port " + PORT);
            while (true) {
                Socket socket = serverSocket.accept();
                pool.execute(new ClientHandler(socket, clientManager, roomManager));
            }
        } catch (IOException e) {
            System.err.println("Erreur serveur : " + e.getMessage());
        } finally {
            pool.shutdown();
        }
    }
}