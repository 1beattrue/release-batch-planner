package ru.mifi.planner;

import static org.junit.jupiter.api.Assertions.*;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MainTest {
    @Test void usageOnMissingArguments() {
        var out = new ByteArrayOutputStream(); var err = new ByteArrayOutputStream();
        assertEquals(2, Main.run(new String[0], new PrintStream(out), new PrintStream(err)));
        assertEquals("", out.toString()); assertTrue(err.toString().startsWith("Usage:"));
    }
    @Test void cliSuccess() {
        var out = new ByteArrayOutputStream(); var err = new ByteArrayOutputStream();
        assertEquals(0, Main.run(new String[]{"1.0.0", "10", "3"}, new PrintStream(out), new PrintStream(err)));
        assertEquals("Release: 1.0.0\nReplicas: 10\nBatch size: 3\nBatches: [3, 3, 3, 1]\n".replace("\n", System.lineSeparator()), out.toString());
        assertEquals("", err.toString());
    }
    @ParameterizedTest @ValueSource(strings={"abc", "2147483648", "1.5"})
    void cliRejectsNonInteger(String replicas) {
        var out = new ByteArrayOutputStream(); var err = new ByteArrayOutputStream();
        assertEquals(2, Main.run(new String[]{"1.0.0", replicas, "1"}, new PrintStream(out), new PrintStream(err)));
        assertEquals("", out.toString()); assertTrue(err.toString().startsWith("ERROR:"));
    }
}
