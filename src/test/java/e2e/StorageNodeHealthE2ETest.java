package e2e;

import Server.protocol.MessageType;
import Server.protocol.Packet;
import java.io.IOException;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StorageNodeHealthE2ETest {

    @Test
    void healthCheckReturnsSuccess() throws IOException {
        try (StorageNodeE2EFixture node = new StorageNodeE2EFixture()) {
            // Sobe um node real em porta aleatoria para testar o protocolo TCP de ponta a ponta.
            node.start();

            // Envia uma mensagem HEALTH, igual a checagem usada para saber se o node esta disponivel.
            Packet response = node.request(MessageType.HEALTH, Map.of(), new byte[0]);

            // Confirma que o node respondeu com sucesso e marcou o status como healthy.
            assertEquals(MessageType.SUCCESS, response.type());
            assertEquals("healthy", response.headers().get("message"));
        }
    }
}
