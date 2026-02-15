package netology;

// Точка входа
public class Main {

    public static void main(String[] args) {

        // Порт указываю прямо как в задании, но понимаю, что в реальном проекте
        // хорошо бы сделать файл конфигурации проекта
        Server server = new Server(9999);

        server.start();
    }
}
