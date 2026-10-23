/*
 * #%L
 * Image encoding and decoding routines.
 * %%
 * Copyright (C) 2005 - 2026 Open Microscopy Environment:
 *   - Board of Regents of the University of Wisconsin-Madison
 *   - Glencoe Software, Inc.
 *   - University of Dundee
 * %%
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice,
 *    this list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 * #L%
 */

package ome.codecs;

import io.airlift.compress.zstd.ZstdCompressor;
import io.airlift.compress.zstd.ZstdDecompressor;
import loci.common.RandomAccessInputStream;
import org.testng.annotations.Test;

import java.util.Arrays;

import static org.testng.AssertJUnit.assertEquals;

public class ZstdCodecTest {

    ZstdCodec codec = new ZstdCodec();

    /** Decompressed content of the frames below: 0, 1, ..., 9, 0, 1, ... (64 bytes). */
    static final byte[] EXPECTED = new byte[64];
    static {
        for (int i = 0; i < EXPECTED.length; i++) {
            EXPECTED[i] = (byte) (i % 10);
        }
    }

    /** Frame written by libtiff 4.7.1 (tiffcp -c zstd); the header omits the content size. */
    static final byte[] FRAME_WITHOUT_SIZE = {40,-75,47,-3,0,96,-123,0,0,80,0,1,2,3,4,5,6,7,8,9,1,0,-21,89,-112};

    static byte[] frameWithSize() {
        ZstdCompressor compressor = new ZstdCompressor();
        byte[] buffer = new byte[compressor.maxCompressedLength(EXPECTED.length)];
        int length = compressor.compress(EXPECTED, 0, EXPECTED.length, buffer, 0, buffer.length);
        byte[] frame = Arrays.copyOf(buffer, length);
        assertEquals(EXPECTED.length, ZstdDecompressor.getDecompressedSize(frame, 0, frame.length));
        return frame;
    }

    @Test
    public void testFrameWithoutSizeHasNoSize() {
        assertEquals(-1, ZstdDecompressor.getDecompressedSize(FRAME_WITHOUT_SIZE, 0, FRAME_WITHOUT_SIZE.length));
    }

    @Test
    public void testDecompressFrameWithSize() throws Exception {
        byte[] frame = frameWithSize();
        assertEquals(EXPECTED, codec.decompress(frame));
        assertEquals(EXPECTED, codec.decompress(frame, new CodecOptions()));
        assertEquals(EXPECTED, codec.decompress(frame, (CodecOptions) null));
    }

    @Test
    public void testFrameSizeTakesPrecedenceOverMaxBytes() throws Exception {
        CodecOptions options = new CodecOptions();
        options.maxBytes = EXPECTED.length * 2;
        assertEquals(EXPECTED, codec.decompress(frameWithSize(), options));
    }

    @Test
    public void testDecompressFrameWithoutSizeUsingMaxBytes() throws Exception {
        CodecOptions options = new CodecOptions();
        options.maxBytes = EXPECTED.length;
        assertEquals(EXPECTED, codec.decompress(FRAME_WITHOUT_SIZE, options));
    }

    @Test
    public void testDecompressFrameWithoutSizeTrimsToDecompressedLength() throws Exception {
        CodecOptions options = new CodecOptions();
        options.maxBytes = EXPECTED.length + 100;
        assertEquals(EXPECTED, codec.decompress(FRAME_WITHOUT_SIZE, options));
    }

    @Test
    public void testDecompressStreamFrameWithoutSizeUsingMaxBytes() throws Exception {
        CodecOptions options = new CodecOptions();
        options.maxBytes = EXPECTED.length;
        try (RandomAccessInputStream in = new RandomAccessInputStream(FRAME_WITHOUT_SIZE)) {
            assertEquals(EXPECTED, codec.decompress(in, options));
        }
    }

    @Test(expectedExceptions = CodecException.class)
    public void testDecompressFrameWithoutSizeOrMaxBytes() throws Exception {
        codec.decompress(FRAME_WITHOUT_SIZE);
    }

    @Test(expectedExceptions = CodecException.class)
    public void testDecompressFrameWithoutSizeAndMaxBytesTooSmall() throws Exception {
        CodecOptions options = new CodecOptions();
        options.maxBytes = EXPECTED.length - 1;
        codec.decompress(FRAME_WITHOUT_SIZE, options);
    }

    @Test(expectedExceptions = CodecException.class)
    public void testDecompressInvalidData() throws Exception {
        codec.decompress(new byte[] {1, 2, 3, 4, 5, 6, 7, 8}, new CodecOptions());
    }
}
