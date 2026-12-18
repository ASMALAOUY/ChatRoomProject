package model;

import java.time.LocalDateTime;

/** Message privé enregistré en base (utilisé pour la livraison aux utilisateurs hors ligne). */
public class PrivateMessage {
    private final int id;
    private final String sender;
    private final String receiver;
    private final String content;
    private final LocalDateTime sentAt;

    public PrivateMessage(int id, String sender, String receiver, String content, LocalDateTime sentAt) {
        this.id = id;
        this.sender = sender;
        this.receiver = receiver;
        this.content = content;
        this.sentAt = sentAt;
    }

    public int getId() { return id; }
    public String getSender() { return sender; }
    public String getReceiver() { return receiver; }
    public String getContent() { return content; }
    public LocalDateTime getSentAt() { return sentAt; }
}