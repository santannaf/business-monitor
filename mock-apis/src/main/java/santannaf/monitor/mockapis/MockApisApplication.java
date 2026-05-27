package santannaf.monitor.mockapis;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;

public final class MockApisApplication {

    private static final String HOST = "localhost";
    private static final int PORT = 9090;

    private MockApisApplication() {
    }

    static void main(String[] args) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(HOST, PORT), 0);

        SaldoAlocadoMock.register(server);
        OrdersUnprocessedMock.register(server);
        DividendsReconciliationMock.register(server);
        OmsFixSessionsMock.register(server);
        ArrayValidationMock.register(server);
        ValidateOneMock.register(server);
        ValidateTwoMock.register(server);
        MultiValidationMock.register(server);

        server.setExecutor(null);
        server.start();

        System.out.println("Mock APIs server started at http://" + HOST + ":" + PORT);
        System.out.println("Registered endpoints:");
        System.out.println("  " + SaldoAlocadoMock.METHOD + " " + SaldoAlocadoMock.PATH);
        System.out.println("  " + OrdersUnprocessedMock.METHOD + " " + OrdersUnprocessedMock.PATH);
        System.out.println("  " + DividendsReconciliationMock.METHOD + " " + DividendsReconciliationMock.PATH);
        System.out.println("  " + OmsFixSessionsMock.METHOD + " " + OmsFixSessionsMock.PATH);
        System.out.println("  " + ArrayValidationMock.METHOD + " " + ArrayValidationMock.PATH);
        System.out.println("  " + ValidateOneMock.METHOD + " " + ValidateOneMock.PATH);
        System.out.println("  " + ValidateTwoMock.METHOD + " " + ValidateTwoMock.PATH);
        System.out.println("  " + MultiValidationMock.METHOD + " " + MultiValidationMock.PATH);
    }
}
