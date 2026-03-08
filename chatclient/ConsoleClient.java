//* File: ConsoleClient.java *//
package chatclient;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.Scanner;

public final class ConsoleClient {
    private static final int PORT = 59001;

    public static void main(String[] args) {
        String host = args.length > 0 ? args[0].trim() : "localhost";

        try (Socket socket = new Socket(host, PORT);
             BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
             PrintWriter out = new PrintWriter(socket.getOutputStream(), true);
             Scanner scanner = new Scanner(System.in)) {

            // Handshake: wait for prompt, then send name.
            String promptLine;
            while ((promptLine = in.readLine()) != null) {
                System.out.println(promptLine);
                if (promptLine.toLowerCase().contains("enter your name")) {
                    break;
                }
            }

            if (promptLine == null) {
                System.out.println("Disconnected before name prompt.");
                return;
            }

            System.out.print("Name: ");
            String name = scanner.nextLine().trim();
            if (name.isEmpty()) {
                name = "Anonymous";
            }
            out.println(name);

            Thread receiver = new Thread(() -> {
                try {
                    String line;
                    while ((line = in.readLine()) != null) {
                        System.out.println(line);
                    }
                    System.out.println("SERVER: Disconnected.");
                } catch (IOException e) {
                    System.out.println("SERVER: Connection error: " + e.getMessage());
                }
            }, "console-receiver");
            receiver.setDaemon(true);
            receiver.start();

            while (true) {
                String msg = scanner.nextLine();
                if (msg == null) {
                    break;
                }
                msg = msg.trim();
                if (msg.equalsIgnoreCase("QUIT")) {
                    break;
                }
                if (!msg.isEmpty()) {
                    out.println(msg);
                }
            }
        } catch (IOException e) {
            System.out.println("Failed to connect to " + host + ":" + PORT + " -> " + e.getMessage());
        }
    }
}
