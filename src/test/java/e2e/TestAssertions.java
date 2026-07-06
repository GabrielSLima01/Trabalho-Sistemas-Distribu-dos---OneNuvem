package e2e;

import java.util.Arrays;
import java.util.Objects;

final class TestAssertions {

    private TestAssertions() {
    }

    static void assertEquals(Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError("Esperado <" + expected + ">, recebido <" + actual + ">");
        }
    }

    static void assertArrayEquals(byte[] expected, byte[] actual) {
        if (!Arrays.equals(expected, actual)) {
            throw new AssertionError("Arrays diferentes");
        }
    }

    static void assertTrue(boolean condition) {
        if (!condition) {
            throw new AssertionError("Condicao deveria ser verdadeira");
        }
    }

    static void assertFalse(boolean condition) {
        if (condition) {
            throw new AssertionError("Condicao deveria ser falsa");
        }
    }
}
