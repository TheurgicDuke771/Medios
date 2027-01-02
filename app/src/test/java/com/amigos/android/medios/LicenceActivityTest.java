package com.amigos.android.medios;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class LicenceActivityTest {
    @Test
    public void joinsLinesOfParagraphs() {
        assertEquals("1. You may copy this text.\n\n(a) Keep the\n(b) notice",
                LicenceActivity.toPlainText(
                        "   1. You may copy\n      this text.\n\n\n\n  (a) Keep the\n  (b) notice\n"));
    }

    @Test
    public void removesMarkdown() {
        assertEquals("Title\n\n- Glide: BSD\n- Guava: Apache 2.0\n\nText",
                LicenceActivity.toPlainText("# Title\n\n- [Glide](https://example.com): [BSD](#b)\n"
                        + "- [Guava](https://example.com): [Apache 2.0](#a)\n\n```\nText\n```\n"));
    }
}
