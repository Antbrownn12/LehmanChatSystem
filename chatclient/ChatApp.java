/* File: ChatApp.java */
package chatclient;

import java.io.IOException;
import java.util.Objects;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.stage.Stage;




public final class ChatApp extends Application {
    private static final int PORT = 59001;

    private TextArea chatArea;
    private TextField inputField;
    private Button sendButton;

    private TextField hostField;
    private TextField nameField;
    private Button connectButton;
    private Label statusLabel;

    private volatile ChatConnection connection;

    @Override
    public void start(Stage stage) {
        chatArea = new TextArea();
        chatArea.setEditable(false);
        chatArea.setWrapText(true);

        inputField = new TextField();
        inputField.setPromptText("Type a message...");
        sendButton = new Button("Send");

        hostField = new TextField("localhost");
        hostField.setPrefColumnCount(14);
        nameField = new TextField();
        nameField.setPromptText("Name");
        nameField.setPrefColumnCount(10);

        connectButton = new Button("Connect");
        statusLabel = new Label("Not connected");

        BorderPane root = new BorderPane();
        root.setPadding(new Insets(10));

        root.setTop(buildConnectionBar());
        root.setCenter(chatArea);
        root.setBottom(buildInputBar());

        setChatControlsEnabled(false);

        connectButton.setOnAction(e -> connect());
        sendButton.setOnAction(e -> sendFromInput());
        inputField.setOnAction(e -> sendFromInput());

        stage.setTitle("Lehman Chat - JavaFX Client");
        stage.setScene(new Scene(root, 700, 450));
        stage.setOnCloseRequest(e -> shutdown());
        stage.show();
    }

    private HBox buildConnectionBar() {
        Label hostLabel = new Label("Server:");
        Label nameLabel = new Label("Name:");

        HBox bar = new HBox(10, hostLabel, hostField, nameLabel, nameField, connectButton, statusLabel);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(0, 0, 10, 0));
        return bar;
    }

    private HBox buildInputBar() {
        HBox bar = new HBox(10, inputField, sendButton);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(10, 0, 0, 0));
        HBox.setMargin(sendButton, new Insets(0, 0, 0, 0));
        inputField.setPrefWidth(560);
        return bar;
    }

    private void connect() {
        String host = hostField.getText().trim();
        String name = nameField.getText().trim();

        if (host.isEmpty()) host = "localhost";
        if (name.isEmpty()) {
            setStatus("Enter a name to connect.");
            return;
        }

        connectButton.setDisable(true);
        hostField.setDisable(true);
        nameField.setDisable(true);
        setStatus("Connecting to " + host + ":" + PORT + "...");

        ChatConnection newConn = new ChatConnection(
                host,
                PORT,
                name,
                msg -> Platform.runLater(() -> chatArea.appendText(msg + "\n")),
                status -> Platform.runLater(() -> setStatus(status)),
                () -> Platform.runLater(() -> {
                    setStatus("Disconnected.");
                    setChatControlsEnabled(false);
                    connectButton.setDisable(false);
                    hostField.setDisable(false);
                    nameField.setDisable(false);
                }),
                () -> Platform.runLater(() -> setChatControlsEnabled(true))
        );

        connection = newConn;

        Thread t = new Thread(() -> {
            try {
                newConn.connect();
            } catch (IOException ex) {
                Platform.runLater(() -> {
                    setStatus("Connection failed: " + ex.getMessage());
                    connectButton.setDisable(false);
                    hostField.setDisable(false);
                    nameField.setDisable(false);
                    setChatControlsEnabled(false);
                });
            }
        }, "fx-connector");
        t.setDaemon(true);
        t.start();
    }

    private void sendFromInput() {
        ChatConnection conn = connection;
        if (conn == null || !conn.isOpen()) return;

        String msg = inputField.getText();
        if (msg == null) return;

        msg = msg.trim();
        if (msg.isEmpty()) return;

        inputField.clear();

        if (msg.equalsIgnoreCase("QUIT")) {
            shutdown();
            return;
        }

        conn.sendLine(msg);
    }

    private void setChatControlsEnabled(boolean enabled) {
        inputField.setDisable(!enabled);
        sendButton.setDisable(!enabled);
        if (enabled) {
            inputField.requestFocus();
        }
    }

    private void setStatus(String s) {
        statusLabel.setText(Objects.requireNonNullElse(s, ""));
    }

    private void shutdown() {
        ChatConnection conn = connection;
        connection = null;
        if (conn != null) {
            conn.close();
        }
    }
    
    public static void main(String[] args) {
        launch(args);
    }
 

 
}