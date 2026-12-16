package org.example;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.net.Socket;
import java.util.Scanner;
import java.util.Set;

/**
  Клиент чата.
 Подключается к серверу, запрашивает никнейм, предоставляет меню:
 1 — отправить личное сообщение,
 2 — отправить широковещательное сообщение,
 3 — выйти из чата.
 В отдельном потоке читает сообщения от сервера и выводит их.
 */
public class ChatClient {

    private static final Logger logger = LoggerFactory.getLogger(ChatClient.class);

    private static final ConfigReader config = ConfigReader.getInstance();

    public static void main(String[] args) {
        try (Socket socket = new Socket(config.getHost(), config.getPort());
             BufferedReader serverReader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
             PrintWriter writer = new PrintWriter(socket.getOutputStream(), true)) {

            System.out.println("Подключено к чат-серверу.");

            System.out.print("Введите ник: ");
            Scanner consoleScanner = new Scanner(System.in);
            String username = consoleScanner.nextLine().trim();

            writer.println(username);

            new Thread(() -> readServerMessages(serverReader), "Reader").start();

            boolean running = true;
            while (running) {
                System.out.println("\n Меню ");
                System.out.println("1. Личное сообщение");
                System.out.println("2. Широковещательное сообщение");
                System.out.println("3. Выйти из чата");
                System.out.print("Выбор: ");

                String choice = consoleScanner.nextLine().trim();
                switch (choice) {
                    case "1" -> sendPrivateMessage(consoleScanner, writer, username);
                    case "2" -> sendBroadcastMessage(consoleScanner, writer, username);
                    case "3" -> { running = false; System.out.println("Выход из чата..."); }
                    default  -> System.out.println("Неверный выбор.");
                }
            }

        } catch (IOException e) {
            logger.error("Ошибка подключения к серверу: {}", e.getMessage(), e);
            System.err.println("Ошибка подключения: " + e.getMessage());
        }
    }

    /**
     * Поток чтения сообщений от сервера.
     * Работает параллельно с вводом пользователя.
     */
    private static void readServerMessages(BufferedReader serverReader) {
        try {
            String line;
            while ((line = serverReader.readLine()) != null) {
                if (line.startsWith("TEXT|")) {
                    System.out.println("\n[Система]: " + line.substring(5));
                } else {
                    Message msg = Message.deserialize(line);
                    System.out.println("\n" + msg.formatForClient());
                }
                // Не печатаем "> " — пусть пользователь сам видит меню
            }
        } catch (IOException e) {
            logger.error("Ошибка чтения от сервера: {}", e.getMessage(), e);
            System.out.println("\nСоединение с сервером разорвано.");
        }
    }

    private static void sendPrivateMessage(Scanner scanner, PrintWriter writer, String username) {
        // Запрашиваем список пользователей через специальное сообщение
        // Сервер должен обработать команду LIST
        writer.println("LIST|" + username + "||");

        // Читаем ответ сервера (список пользователей)
        // В реальном коде лучше использовать отдельный механизм,
        // но для простоты читаем следующую строку
        try {
            Thread.sleep(500); // ждём ответ
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        System.out.println("Введите ник получателя: ");
        String recipient = scanner.nextLine().trim();

        System.out.println("Введите сообщение: ");
        String text = scanner.nextLine().trim();

        Message msg = new Message(username, recipient, text, MessageType.PRIVATE);
        writer.println(msg.serialize());
    }

    private static void sendBroadcastMessage(Scanner scanner, PrintWriter writer, String username) {
        System.out.println("Введите сообщение для всех: ");
        String text = scanner.nextLine().trim();

        Message msg = new Message(username, null, text, MessageType.BROADCAST);
        writer.println(msg.serialize());
    }
}