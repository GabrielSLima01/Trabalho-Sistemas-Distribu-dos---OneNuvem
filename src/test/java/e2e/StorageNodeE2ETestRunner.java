package e2e;

public final class StorageNodeE2ETestRunner {

    private StorageNodeE2ETestRunner() {
    }

    public static void main(String[] args) throws Exception {
        new StorageNodeHealthE2ETest().healthCheckReturnsSuccess();
        new StorageNodeChunkLifecycleE2ETest().storesReadsAndDeletesChunk();
        new StorageNodeInvalidChecksumE2ETest().rejectsChunkWithInvalidChecksum();
        System.out.println("Storage node E2E tests passed");
    }
}
