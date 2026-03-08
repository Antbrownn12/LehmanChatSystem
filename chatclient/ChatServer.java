
package chatclient;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class ChatServer {
    public static final int PORT = 59001;

    private static final Set<ClientHandler> CLIENTS = ConcurrentHashMap.newKeySet();

    public static void main(String[] args) {
        System.out.println("The chat server is running. Awaiting connection at port " + PORT + "...");

        try (ServerSocket listener = new ServerSocket(PORT)) {
            while (true) {
                Socket socket = listener.accept();
                System.out.println("New client connected: " + socket.getRemoteSocketAddress());
                ClientHandler handler = new ClientHandler(socket);
                new Thread(handler, "client-" + socket.getRemoteSocketAddress()).start();
            }
        } catch (IOException e) {
            System.out.println("Error starting the server: " + e.getMessage());
        }
    }

    private static void broadcast(String message) {
        for (ClientHandler c : CLIENTS) {
            c.send(message);
        }
    }

    private static boolean nameTaken(String name) {
        for (ClientHandler c : CLIENTS) {
            if (name.equalsIgnoreCase(c.name)) return true;
        }
        return false;
    }

    private static String normalizeName(String raw) {
        String n = Objects.requireNonNullElse(raw, "").trim();
        if (n.isEmpty()) return "Anonymous";
        n = n.replaceAll("\\s+", " ");
        if (n.length() > 20) n = n.substring(0, 20);
        return n;
    }

    private static String uniqueName(String base) {
        String candidate = base;
        int suffix = 2;
        while (nameTaken(candidate)) {
            candidate = base + suffix;
            suffix++;
        }
        return candidate;
    }

    private static final class ClientHandler implements Runnable {
        private final Socket socket;
        private PrintWriter out;
        private BufferedReader in;
        private volatile String name = "Anonymous";
        private boolean registered = false;

        private ClientHandler(Socket socket) {
            this.socket = socket;
        }

        @Override
        public void run() {
            try {
                in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);

                out.println("SERVER: Enter your name:");
                System.out.println("WAITING_FOR_NAME from " + socket.getRemoteSocketAddress());
                String proposed = in.readLine();
                if (proposed == null) return;

                name = uniqueName(normalizeName(proposed));
                System.out.println("NAME: " + name + " @ " + socket.getRemoteSocketAddress());

                CLIENTS.add(this);
                registered = true;

                out.println("SERVER: Welcome, " + name + "! Type QUIT to exit.");
                broadcast("SERVER: " + name + " has joined the chat.");
                System.out.println("JOIN: " + name);

                String line;
                while ((line = in.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty()) continue;

                    if (line.equalsIgnoreCase("QUIT")) {
                        System.out.println("QUIT: " + name);
                        break;
                    }

                    System.out.println("MSG: " + name + ": " + line);
                    broadcast(name + ": " + line);
                }
            } catch (IOException e) {
                System.out.println("IO: " + name + " -> " + e.getMessage());
            } finally {
                if (registered) {
                    CLIENTS.remove(this);
                    broadcast("SERVER: " + name + " has left the chat.");
                    System.out.println("LEAVE: " + name);
                }
                closeQuietly();
            }
        }

        private void send(String message) {
            PrintWriter w = out;
            if (w != null) w.println(message);
        }

        private void closeQuietly() {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }
    }
}