package org.example;

public record Message(String sender, String receiver, String text, MessageType type) {

    public String formatForClient() {
        String target = (type == MessageType.BROADCAST || type == MessageType.SYSTEM)
                ? "ALL"
                : receiver;
        return "[" + sender + " → " + target + "]: " + text;
    }

    public String serialize() {
        return type.name() + "|" + sender + "|" + (receiver == null ? "" : receiver) + "|" + text;
    }

      //Десериализация из строки.
    public static Message deserialize(String line) {
        String[] parts = line.split("\\|", 4);
        if (parts.length != 4) {
            throw new IllegalArgumentException("Неверный формат сообщения: " + line);
        }
        MessageType type = MessageType.valueOf(parts[0]);
        String sender = parts[1];
        String receiver = parts[2].isEmpty() ? null : parts[2];
        String text = parts[3];
        return new Message(sender, receiver, text, type);
    }
}