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
            node.start();

            Packet response = node.request(MessageType.HEALTH, Map.of(), new byte[0]);

            assertEquals(MessageType.SUCCESS, response.type());
            assertEquals("healthy", response.headers().get("message"));
        }
    }
}
