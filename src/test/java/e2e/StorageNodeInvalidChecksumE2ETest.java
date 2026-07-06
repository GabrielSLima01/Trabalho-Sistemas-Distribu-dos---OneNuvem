package e2e;

import Server.protocol.MessageType;
import Server.protocol.Packet;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StorageNodeInvalidChecksumE2ETest {

    @Test
    void rejectsChunkWithInvalidChecksum() throws IOException {
        try (StorageNodeE2EFixture node = new StorageNodeE2EFixture()) {
            // Sobe um node real para validar a protecao contra payload corrompido.
            node.start();
            String fileId = "file-invalid-checksum";
            byte[] payload = "payload real".getBytes(StandardCharsets.UTF_8);

            // Envia STORE_CHUNK com checksum incorreto para simular chunk alterado ou corrompido.
            Packet response = node.request(
                    MessageType.STORE_CHUNK,
                    Map.of(
                            "fileId", fileId,
                            "chunkIndex", "1",
                            "checksum", "checksum-incorreto"
                    ),
                    payload
            );

            // Confirma que o node rejeitou a escrita e nao criou arquivo no storage.
            assertEquals(MessageType.ERROR, response.type());
            assertTrue(response.headers().get("message").startsWith("Checksum invalido"));
            assertFalse(Files.exists(node.storagePath().resolve(fileId).resolve("1.chk")));
        }
    }
}
