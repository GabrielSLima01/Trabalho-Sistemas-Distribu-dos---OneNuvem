package Server.storage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import Server.serverbase.NodeLogger;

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
        return Files.exists(chunkPath(fileId, chunkIndex));
    }

    public void saveChunk(String fileId, int chunkIndex, byte[] data) throws IOException {
        Path path = chunkPath(fileId, chunkIndex);
        Files.createDirectories(path.getParent());
        Files.write(path, data);
        NodeLogger.info("file_storage", "Chunk salvo: fileId=" + fileId + " chunk=" + chunkIndex);
    }

    public byte[] readChunk(String fileId, int chunkIndex) throws IOException {
        return Files.readAllBytes(chunkPath(fileId, chunkIndex));
    }

    public void deleteChunk(String fileId, int chunkIndex) throws IOException {
        Path path = chunkPath(fileId, chunkIndex);
        Files.deleteIfExists(path);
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
}
