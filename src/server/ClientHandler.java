package server;

import dao.MessageDAO;
import dao.PrivateMessageDAO;
import dao.UserDAO;
import model.Message;
import model.PrivateMessage;
import model.User;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Un thread par client connecté.
 * Protocole texte (une commande par ligne, champs séparés par '|') :
 *   Client -> Serveur : REGISTER|user|AAAA-MM-JJ|pass  LOGIN|user|pass  ROOMS  CONTACTS  CREATE|salon
 *                       JOIN|salon  MSG|texte  PM|destinataire|texte  LEAVE  LOGOUT
 *   Serveur -> Client : REGISTER_OK|REGISTER_FAIL|raison  LOGIN_OK|user  LOGIN_FAIL|raison
 *                       ROOMS|a,b,c  CONTACTS|nom:1,nom:0  JOINED|salon  ROOM_FAIL|raison
 *                       MSG|salon|auteur|HH:mm|texte  PMSG|de|a|HH:mm|texte  PMSTATUS|nom|offline
 *                       SYS|salon|texte  USERS|salon|a,b  ERROR|raison
 */
public class ClientHandler implements Runnable {

    private static final Pattern USER_NAME = Pattern.compile("[\\p{L}0-9_\\-]{3,20}");
    private static final Pattern ROOM_NAME = Pattern.compile("[\\p{L}0-9_\\-]{2,30}");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final int HISTORY_SIZE = 50;
    private static final int MIN_AGE = 18;

    private final Socket socket;
    private final ClientManager clientManager;
    private final RoomManager roomManager;
    private final UserDAO userDAO = new UserDAO();
    private final MessageDAO messageDAO = new MessageDAO();
    private final PrivateMessageDAO pmDAO = new PrivateMessageDAO();

    private BufferedReader in;
    private PrintWriter out;
    private volatile String username;
    private volatile String currentRoom;

    public ClientHandler(Socket socket, ClientManager clientManager, RoomManager roomManager) {
        this.socket = socket;
        this.clientManager = clientManager;
        this.roomManager = roomManager;
    }

    public String getUsername() { return username; }

    public String getCurrentRoom() { return currentRoom; }

    /** Envoi thread-safe (plusieurs threads peuvent écrire vers ce client). */
    public synchronized void send(String message) {
        if (out != null) out.println(message);
    }

    @Override
    public void run() {
        try {
            in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
            String line;
            while ((line = in.readLine()) != null) {
                handle(line);
            }
        } catch (IOException e) {
            // client déconnecté
        } finally {
            cleanup();
        }
    }

    private void handle(String line) {
        if (line.isBlank()) return;
        String[] p = line.split("\\|", 2);
        String cmd = p[0];
        String arg = p.length > 1 ? p[1] : "";

        switch (cmd) {
            case "REGISTER" -> register(arg);
            case "LOGIN" -> login(arg);
            default -> {
                if (username == null) send("ERROR|Veuillez vous connecter d'abord");
                else handleAuthenticated(cmd, arg);
            }
        }
    }

    private void handleAuthenticated(String cmd, String arg) {
        switch (cmd) {
            case "ROOMS" -> send(roomManager.roomsMessage());
            case "CONTACTS" -> send(clientManager.contactsMessage());
            case "CREATE" -> createRoom(arg.trim());
            case "JOIN" -> joinRoom(arg.trim());
            case "MSG" -> chat(arg);
            case "PM" -> privateMessage(arg);
            case "LEAVE" -> leaveRoom();
            case "LOGOUT" -> closeSocket();
            default -> send("ERROR|Commande inconnue : " + cmd);
        }
    }

    // ---------- Authentification ----------
    private void register(String arg) {
        // Format : utilisateur|AAAA-MM-JJ|motdepasse
        String[] c = arg.split("\\|", 3);
        if (c.length < 3) { send("REGISTER_FAIL|Données invalides"); return; }
        String user = c[0].trim(), pass = c[2];

        LocalDate birth;
        try {
            birth = LocalDate.parse(c[1]);
        } catch (DateTimeParseException e) {
            send("REGISTER_FAIL|Date de naissance invalide");
            return;
        }
        int age = Period.between(birth, LocalDate.now()).getYears();

        if (!USER_NAME.matcher(user).matches()) {
            send("REGISTER_FAIL|Nom invalide (3-20 caractères : lettres, chiffres, _ ou -)");
        } else if (birth.isAfter(LocalDate.now()) || age > 120) {
            send("REGISTER_FAIL|Date de naissance invalide");
        } else if (age < MIN_AGE) {
            send("REGISTER_FAIL|Inscription réservée aux personnes de " + MIN_AGE + " ans ou plus");
        } else if (pass.length() < 4) {
            send("REGISTER_FAIL|Mot de passe trop court (4 caractères minimum)");
        } else if (userDAO.exists(user)) {
            send("REGISTER_FAIL|Ce nom d'utilisateur existe déjà");
        } else if (userDAO.register(user, pass, birth)) {
            send("REGISTER_OK|" + user);
            clientManager.broadcastAll(clientManager.contactsMessage());   // le nouveau compte apparaît dans les listes
        } else {
            send("REGISTER_FAIL|Erreur serveur");
        }
    }

    private void login(String arg) {
        if (username != null) return;
        String[] c = arg.split("\\|", 2);
        if (c.length < 2) { send("LOGIN_FAIL|Données invalides"); return; }
        User u = userDAO.authenticate(c[0].trim(), c[1]);
        if (u == null) {
            send("LOGIN_FAIL|Identifiants incorrects");
        } else if (!clientManager.tryAdd(u.getUsername(), this)) {
            send("LOGIN_FAIL|Cet utilisateur est déjà connecté");
        } else {
            username = u.getUsername();
            System.out.println("[+] " + username + " connecté (" + clientManager.count() + " en ligne)");
            send("LOGIN_OK|" + username);
            deliverPendingMessages();
            clientManager.broadcastAll(clientManager.contactsMessage());
        }
    }

    // ---------- Salons ----------
    private void createRoom(String name) {
        if (!ROOM_NAME.matcher(name).matches()) {
            send("ROOM_FAIL|Nom de salon invalide (2-30 caractères : lettres, chiffres, _ ou -)");
        } else if (roomManager.createRoom(name)) {
            clientManager.broadcastAll(roomManager.roomsMessage());
        } else {
            send("ROOM_FAIL|Ce salon existe déjà");
        }
    }

    private void joinRoom(String room) {
        if (!roomManager.exists(room)) { send("ROOM_FAIL|Salon introuvable"); return; }
        leaveRoom();
        roomManager.join(room, this);
        currentRoom = room;
        send("JOINED|" + room);

        List<Message> history = messageDAO.getHistory(room, HISTORY_SIZE);
        for (Message m : history) {
            send("MSG|" + room + "|" + m.getSender() + "|" + m.getSentAt().format(TIME) + "|" + m.getContent());
        }
        roomManager.broadcast(room, "SYS|" + room + "|" + username + " a rejoint le salon");
        roomManager.broadcastUsers(room);
    }

    private void leaveRoom() {
        String room = currentRoom;
        if (room == null) return;
        currentRoom = null;
        roomManager.leave(room, this);
        roomManager.broadcast(room, "SYS|" + room + "|" + username + " a quitté le salon");
        roomManager.broadcastUsers(room);
    }

    // ---------- Messages ----------
    private void chat(String text) {
        String room = currentRoom;
        if (room == null) { send("ERROR|Rejoignez d'abord un salon"); return; }
        text = text.strip();
        if (text.isEmpty()) return;
        if (text.length() > 500) text = text.substring(0, 500);

        messageDAO.save(new Message(username, room, text, null));
        roomManager.broadcast(room, "MSG|" + room + "|" + username + "|" + LocalTime.now().format(TIME) + "|" + text);
    }

    /** Message privé : PM|destinataire|texte. Le destinataire peut être hors ligne (message gardé en base). */
    private void privateMessage(String arg) {
        String[] c = arg.split("\\|", 2);
        if (c.length < 2 || c[0].isBlank() || c[1].isBlank()) {
            send("ERROR|Usage : /pm nom_utilisateur message");
            return;
        }
        String targetName = c[0].trim();
        String text = c[1].strip();
        if (text.length() > 500) text = text.substring(0, 500);

        ClientHandler target = clientManager.find(targetName);
        String receiver = target != null ? target.getUsername() : userDAO.findUsername(targetName);
        if (receiver == null) {
            send("ERROR|Utilisateur introuvable : " + targetName);
            return;
        }
        if (receiver.equalsIgnoreCase(username)) {
            send("ERROR|Vous ne pouvez pas vous écrire à vous-même");
            return;
        }

        boolean online = target != null;
        boolean saved = pmDAO.save(username, receiver, text, online);
        if (!online && !saved) {
            send("ERROR|Message non envoyé (erreur serveur)");
            return;
        }

        String line = "PMSG|" + username + "|" + receiver + "|" + LocalTime.now().format(TIME) + "|" + text;
        if (online) target.send(line);
        send(line);                                           // copie pour l'expéditeur
        if (!online) send("PMSTATUS|" + receiver + "|offline");
    }

    /** Envoie à l'utilisateur qui vient de se connecter les messages privés reçus pendant son absence. */
    private void deliverPendingMessages() {
        List<PrivateMessage> pending = pmDAO.fetchUndelivered(username);
        if (pending.isEmpty()) return;
        List<Integer> ids = new ArrayList<>();
        for (PrivateMessage m : pending) {
            send("PMSG|" + m.getSender() + "|" + username + "|" + formatTime(m.getSentAt()) + "|" + m.getContent());
            ids.add(m.getId());
        }
        pmDAO.markDelivered(ids);
    }

    private static String formatTime(LocalDateTime t) {
        return t.toLocalDate().equals(LocalDate.now())
                ? t.format(TIME)
                : t.format(DateTimeFormatter.ofPattern("dd/MM HH:mm"));
    }

    // ---------- Fermeture ----------
    private void closeSocket() {
        try { socket.close(); } catch (IOException ignored) { }
    }

    private void cleanup() {
        if (username != null) {
            leaveRoom();
            clientManager.remove(username, this);
            clientManager.broadcastAll(clientManager.contactsMessage());
            System.out.println("[-] " + username + " déconnecté (" + clientManager.count() + " en ligne)");
        }
        closeSocket();
    }
}