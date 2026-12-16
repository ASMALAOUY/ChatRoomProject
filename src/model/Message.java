package model;

import java.time.LocalDateTime;

public class Message {
    private final String sender;
    private final String room;
    private final String content;
    private final LocalDateTime sentAt;

    public Message(String sender, String room, String content, LocalDateTime sentAt) {
        this.sender = sender;
        this.room = room;
        this.content = content;
        this.sentAt = sentAt;
    }

    public String getSender() { return sender; }
    public String getRoom() { return room; }
    public String getContent() { return content; }
    public LocalDateTime getSentAt() { return sentAt; }
}