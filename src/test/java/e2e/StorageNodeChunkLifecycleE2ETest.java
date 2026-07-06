package e2e;

import Common.util.ChecksumUtil;
import Server.protocol.MessageType;
import Server.protocol.Packet;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Map;

class StorageNodeChunkLifecycleE2ETest {

    void storesReadsAndDeletesChunk() throws IOException {
        try (StorageNodeE2EFixture node = new StorageNodeE2EFixture()) {
            // Sobe um node real com storage temporario para validar o ciclo completo do chunk.
            node.start();
            String fileId = "file-e2e";
            int chunkIndex = 0;
            byte[] payload = "conteudo do chunk".getBytes(StandardCharsets.UTF_8);

            // Envia STORE_CHUNK com checksum correto e verifica se o arquivo foi persistido.
            Packet storeResponse = node.request(
                    MessageType.STORE_CHUNK,
                    Map.of(
                            "fileId", fileId,
                            "chunkIndex", String.valueOf(chunkIndex),
                            "checksum", ChecksumUtil.sha256(payload)
                    ),
                    payload
            );
            TestAssertions.assertEquals(MessageType.SUCCESS, storeResponse.type());
            TestAssertions.assertEquals("Chunk salvo", storeResponse.headers().get("message"));
            TestAssertions.assertTrue(Files.exists(node.storagePath().resolve(fileId).resolve(chunkIndex + ".chk")));

            // Envia READ_CHUNK e garante que o conteudo retornado e igual ao payload salvo.
            Packet readResponse = node.request(
                    MessageType.READ_CHUNK,
                    Map.of("fileId", fileId, "chunkIndex", String.valueOf(chunkIndex)),
                    new byte[0]
            );
            TestAssertions.assertEquals(MessageType.FILE_DATA, readResponse.type());
            TestAssertions.assertArrayEquals(payload, readResponse.payload());

            // Envia DELETE_CHUNK e confirma que o arquivo deixou de existir no storage.
            Packet deleteResponse = node.request(
                    MessageType.DELETE_CHUNK,
                    Map.of("fileId", fileId, "chunkIndex", String.valueOf(chunkIndex)),
                    new byte[0]
            );
            TestAssertions.assertEquals(MessageType.SUCCESS, deleteResponse.type());
            TestAssertions.assertFalse(Files.exists(node.storagePath().resolve(fileId).resolve(chunkIndex + ".chk")));
        }
    }
}
