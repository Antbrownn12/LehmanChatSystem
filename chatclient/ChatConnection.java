
package chatclient;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

public final class ChatConnection {
    private final String host;
    private final int port;
    private final String name;

    private final Consumer<String> onMessage;
    private final Consumer<String> onStatus;
    private final Runnable onDisconnected;
    private final Runnable onReadyToChat;

    private final Object sendLock = new Object();
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicBoolean nameSent = new AtomicBoolean(false);

    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;

    private Thread listenerThread;

    public ChatConnection(
            String host,
            int port,
            String name,
            Consumer<String> onMessage,
            Consumer<String> onStatus,
            Runnable onDisconnected,
            Runnable onReadyToChat
    ) {
        this.host = host;
        this.port = port;
        this.name = name;
        this.onMessage = onMessage;
        this.onStatus = onStatus;
        this.onDisconnected = onDisconnected;
        this.onReadyToChat = onReadyToChat;
    }

    public void connect() throws IOException {
        socket = new Socket(host, port);
        in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        out = new PrintWriter(socket.getOutputStream(), true);
        running.set(true);

        // Send name immediately (first line protocol).
        sendNameOnce();

        onStatus.accept("Connected as " + name + ".");
        onReadyToChat.run();

        listenerThread = new Thread(this::listenLoop, "chat-listener");
        listenerThread.setDaemon(true);
        listenerThread.start();
    }

    public boolean isOpen() {
        return running.get()
                && socket != null
                && socket.isConnected()
                && !socket.isClosed();
    }

    public void sendLine(String line) {
        if (!isOpen()) return;

        // Ensure name is always sent before any message.
        if (!nameSent.get()) {
            sendNameOnce();
        }

        synchronized (sendLock) {
            out.println(line);
        }
    }

    public void close() {
        running.set(false);
        safeClose();
    }

    private void listenLoop() {
        try {
            String line;
            while (running.get() && (line = in.readLine()) != null) {
                onMessage.accept(line);
            }
        } catch (IOException e) {
            if (running.get()) {
                onStatus.accept("Connection error: " + e.getMessage());
            }
        } finally {
            running.set(false);
            safeClose();
            onDisconnected.run();
        }
    }

    private void sendNameOnce() {
        if (!nameSent.compareAndSet(false, true)) return;

        synchronized (sendLock) {
            out.println(name);
        }
    }

    private void safeClose() {
        try {
            if (socket != null) socket.close();
        } catch (IOException ignored) {
        }
    }
}