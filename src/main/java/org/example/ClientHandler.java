package org.example;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.net.Socket;

/**
 Обработчик подключения клиента.
 Работает в отдельном потоке. Отвечает за:
 - чтение сообщений от клиента,
 - регистрацию никнейма,
 - маршрутизацию сообщений (личное/широковещательное),
 - отправку сообщений клиенту.
 */
public class ClientHandler implements Runnable {

    private static final Logger logger = LoggerFactory.getLogger(ClientHandler.class);

    private final Socket socket;
    private final ChatServer server;

    private BufferedReader reader;
    private PrintWriter writer;
    private String nickname;

    public ClientHandler(Socket socket, ChatServer server) {
        this.socket = socket;
        this.server = server;
    }

    @Override
    public void run() {
        try {
            reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            writer = new PrintWriter(new OutputStreamWriter(socket.getOutputStream()), true);

            // Первый шаг: клиент отправляет никнейм
            nickname = reader.readLine();
            if (nickname == null || nickname.isBlank()) {
                sendText("Никнейм не может быть пустым. Отключение.");
                socket.close();
                return;
            }

            // Проверяем, не занят ли ник
            if (server.getConnectedUsers().contains(nickname)) {
                sendText("Никнейм '" + nickname + "' уже занят. Отключение.");
                socket.close();
                return;
            }

            // Регистрируем клиента
            server.addClient(nickname, this);
            sendText("Добро пожаловать, " + nickname + "!");

            // Основной цикл: читаем сообщения от клиента
            String line;
            while ((line = reader.readLine()) != null) {
                processMessage(line);
            }

        } catch (IOException e) {
            logger.error("Ошибка при работе с клиентом {}: {}", nickname, e.getMessage(), e);
        } finally {
            // Корректное закрытие соединения
            cleanup();
        }
    }

    private void processMessage(String line) {
        // Обработка команды получения списка пользователей
        if (line.startsWith("LIST|")) {
            String requester = line.split("\\|")[1];
            String userList = String.join(", ", server.getConnectedUsers());
            sendText("Подключённые пользователи: " + userList);
            return;
        }

        try {
            Message message = Message.deserialize(line);
            logger.info("Получено сообщение от {}: {}", message.sender(), message.text());

            switch (message.type()) {
                case PRIVATE -> server.sendPrivateMessage(message);
                case BROADCAST -> server.broadcastMessage(message);
                default -> logger.warn("Неизвестный тип сообщения: {}", message.type());
            }
        } catch (IllegalArgumentException e) {
            logger.warn("Неверный формат сообщения от {}: {}", nickname, line);
            sendText("Ошибка формата сообщения.");
        }
    }

    public void sendMessage(Message message) {
        if (writer != null) {
            writer.println(message.serialize());
        }
    }

    public void sendText(String text) {
        if (writer != null) {
            writer.println("TEXT|" + text);
        }
    }

    private void cleanup() {
        if (nickname != null) {
            server.removeClient(nickname);
        }
        try {
            if (reader != null) reader.close();
            if (writer != null) writer.close();
            if (socket != null) socket.close();
        } catch (IOException e) {
            logger.error("Ошибка при закрытии соединения с {}: {}", nickname, e.getMessage(), e);
        }
        logger.info("Соединение с {} закрыто.", nickname);
    }
}