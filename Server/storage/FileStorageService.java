package Server.storage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import Server.serverbase.NodeLogger;
import Common.util.ChecksumUtil;

public class FileStorageService {

    private final String storagePath;

    public FileStorageService(String storagePath) {
        this.storagePath = storagePath;
        File directory = new File(storagePath);
        if (!directory.exists()) {
            directory.mkdirs();
        }
    }

    public boolean chunkExists(String fileId, int chunkIndex) {
        return Files.exists(chunkPath(fileId, chunkIndex)) && Files.exists(checksumPath(fileId, chunkIndex));
    }

    public void saveChunk(String fileId, int chunkIndex, byte[] data) throws IOException {
        Path path = chunkPath(fileId, chunkIndex);
        Files.createDirectories(path.getParent());
        Files.write(path, data);

        // persiste o checksum junto ao chunk para validação futura na leitura
        String checksum = ChecksumUtil.sha256(data);
        Files.writeString(checksumPath(fileId, chunkIndex), checksum);

        NodeLogger.info("file_storage", "Chunk salvo: fileId=" + fileId + " chunk=" + chunkIndex);
    }

    public byte[] readChunk(String fileId, int chunkIndex) throws IOException {
        Path path = chunkPath(fileId, chunkIndex);
        byte[] data = Files.readAllBytes(path);

        // lê o checksum salvo junto ao chunk
        Path checksumPath = checksumPath(fileId, chunkIndex);
        if (Files.exists(checksumPath)) {
            String savedChecksum = Files.readString(checksumPath).trim();
            String actualChecksum = ChecksumUtil.sha256(data);
            if (!actualChecksum.equals(savedChecksum)) {
                NodeLogger.error("read_chunk", "Checksum divergente ao ler do disco: fileId=" + fileId + " chunk=" + chunkIndex);
                throw new IOException("Chunk corrompido em disco: fileId=" + fileId + " chunk=" + chunkIndex);
            }
        }

        return data;
    }

    public void deleteChunk(String fileId, int chunkIndex) throws IOException {
        Path path = chunkPath(fileId, chunkIndex);
        Files.deleteIfExists(path);
        Files.deleteIfExists(checksumPath(fileId, chunkIndex)); // ← linha nova

        Path parent = path.getParent();
        if (parent != null) {
            try {
                Files.deleteIfExists(parent);
            } catch (IOException ignored) {
            }
        }
        NodeLogger.info("file_storage", "Chunk removido: fileId=" + fileId + " chunk=" + chunkIndex);
    }

    private Path chunkPath(String fileId, int chunkIndex) {
        return Path.of(storagePath, fileId, chunkIndex + ".chk");
    }

    private Path checksumPath(String fileId, int chunkIndex) {
        return Path.of(storagePath, fileId, chunkIndex + ".sha256");
    }
}
