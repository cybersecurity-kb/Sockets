package org.example;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 Сервер чата.
 Принимает подключения клиентов и создаёт для каждого отдельный поток
 Использует ConcurrentHashMap для потокобезопасного доступа к карте клиентов
 */
public class ChatServer {

    private static final Logger logger = LoggerFactory.getLogger(ChatServer.class);

    private final Map<String, ClientHandler> clients = new ConcurrentHashMap<>();

    private final int port;

    public ChatServer(int port) {
        this.port = port;
    }

    /**
     * Запуск сервера.
     * Бесконечный цикл accept ждёт новых подключений.
     * Каждое подключение обрабатывается в отдельном потоке.
     */
    public void start() {
        logger.info("Сервер запущен на порту {}", port);
        System.out.println("Сервер запущен на порту " + port);

        try (ServerSocket serverSocket = new ServerSocket(port)) {
            while (true) {
                Socket clientSocket = serverSocket.accept();
                logger.info("Новое подключение: {}", clientSocket.getRemoteSocketAddress());

                // Создаём обработчик и запускаем в отдельном потоке
                ClientHandler handler = new ClientHandler(clientSocket, this);
                new Thread(handler, "Client-" + clientSocket.getPort()).start();
            }
        } catch (IOException e) {
            logger.error("Ошибка сервера: {}", e.getMessage(), e);
            System.err.println("Ошибка сервера: " + e.getMessage());
        }
    }

    /**
     * Регистрация клиента в карте.
     * Вызывается ClientHandler после получения никнейма.
     */
    public void addClient(String nickname, ClientHandler handler) {
        clients.put(nickname, handler);
        logger.info("Клиент подключён: {}. Всего клиентов: {}", nickname, clients.size());

        // Уведомляем всех, что новый пользователь зашёл
        broadcastSystemMessage(nickname + " присоединился к чату.");
    }

    /**
     * Удаление клиента из карты.
     * Вызывается ClientHandler при отключении.
     */
    public void removeClient(String nickname) {
        clients.remove(nickname);
        logger.info("Клиент отключён: {}. Осталось клиентов: {}", nickname, clients.size());

        // Уведомляем всех, что пользователь вышел
        broadcastSystemMessage(nickname + " покинул чат.");
    }

    public java.util.Set<String> getConnectedUsers() {
        return clients.keySet();
    }

    public void sendPrivateMessage(Message message) {
        ClientHandler recipient = clients.get(message.receiver());
        if (recipient != null) {
            recipient.sendMessage(message);
            logger.info("Личное сообщение от {} к {}: {}",
                    message.sender(), message.receiver(), message.text());
        } else {
            // Получатель не найден — отправляем ошибку отправителю
            ClientHandler sender = clients.get(message.sender());
            if (sender != null) {
                sender.sendText("Пользователь '" + message.receiver() + "' не найден.");
            }
            logger.warn("Попытка отправить сообщение несуществующему пользователю: {}",
                    message.receiver());
        }
    }


    public void broadcastMessage(Message message) {
        logger.info("Широковещательное сообщение от {}: {}",
                message.sender(), message.text());
        for (ClientHandler client : clients.values()) {
            client.sendMessage(message);
        }
    }

    private void broadcastSystemMessage(String text) {
        Message systemMsg = new Message("SYSTEM", null, text, MessageType.SYSTEM);
        for (ClientHandler client : clients.values()) {
            client.sendMessage(systemMsg);
        }
    }

    public static void main(String[] args) {
        int port = ConfigReader.getInstance().getPort();
        ChatServer server = new ChatServer(port);
        server.start();
    }
}