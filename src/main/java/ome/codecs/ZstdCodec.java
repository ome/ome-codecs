/*
 * #%L
 * Image encoding and decoding routines.
 * %%
 * Copyright (C) 2005 - 2022 Open Microscopy Environment:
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

import loci.common.RandomAccessInputStream;
import java.io.IOException;
import java.util.Arrays;
import io.airlift.compress.MalformedInputException;
import io.airlift.compress.zstd.ZstdDecompressor;

/**
 * This class implements Zstandard decompression.
 *
 * @author Wim Pomp w.pomp at nki.nl
 */
public class ZstdCodec extends BaseCodec {

  /* @see BaseCodec#compress(byte[], CodecOptions) */
  @Override
  public byte[] compress(byte[] data, CodecOptions options)
    throws CodecException
  {
    if (data == null || data.length == 0)
      throw new IllegalArgumentException("No data to compress");
    // TODO: Add compression support.
    throw new UnsupportedCompressionException("Zstandard Compression not currently supported.");
  }

  /* @see BaseCodec#decompress(RandomAccessInputStream, CodecOptions) */
  @Override
  public byte[] decompress(RandomAccessInputStream in, CodecOptions options)
    throws CodecException, IOException
  {
    long byteCount = in.length() - in.getFilePointer();
    if (byteCount > Integer.MAX_VALUE || byteCount < 0) {
      throw new CodecException("Integer overflow detected when calculating file byteCount.");
    }
    byte[] data = new byte[(int) byteCount];
    in.readFully(data);
    return decompress(data, options);
  }

  /* @see BaseCodec#decompress(byte[]) */
  @Override
  public byte[] decompress(byte[] data)
    throws CodecException
  {
    return decompress(data, 0, data.length);
  }

  /**
   * Decompresses data. If the Zstandard frame header does not record the
   * decompressed size (e.g. frames written by libtiff's streaming encoder),
   * {@link CodecOptions#maxBytes options.maxBytes} is used as the maximum
   * decompressed size instead.
   *
   * @see BaseCodec#decompress(byte[], CodecOptions)
   */
  @Override
  public byte[] decompress(byte[] data, CodecOptions options)
    throws CodecException
  {
    int maxBytes = options == null ? 0 : options.maxBytes;
    return decompress(data, 0, data.length, maxBytes);
  }

  /**
   * Decompresses a block of data of specified length from an initial offset.
   *
   * @param data The data to be decompressed.
   * @param inputOffset The position of the input data at which to begin decompression.
   * @param length The length of input data to be decompressed.
   * @return The decompressed data.
   * @throws CodecException If data is not valid, or if the frame header does
   *   not record the decompressed size.
   */
  public byte[] decompress(byte[] data, int inputOffset, int length)
    throws CodecException
  {
    return decompress(data, inputOffset, length, 0);
  }

  /**
   * Decompresses a block of data of specified length from an initial offset.
   *
   * @param data The data to be decompressed.
   * @param inputOffset The position of the input data at which to begin decompression.
   * @param length The length of input data to be decompressed.
   * @param maxBytes The maximum decompressed size, used only when the frame
   *   header does not record the decompressed size; 0 if unknown.
   * @return The decompressed data.
   * @throws CodecException If data is not valid, or if the decompressed size
   *   is neither recorded in the frame header nor given by maxBytes.
   */
  public byte[] decompress(byte[] data, int inputOffset, int length, int maxBytes)
    throws CodecException
  {
    ZstdDecompressor decompressor = new ZstdDecompressor();
    long decompressedSize;
    try {
      decompressedSize = ZstdDecompressor.getDecompressedSize(data, inputOffset, length);
    }
    catch(MalformedInputException e) {
      throw new CodecException(e);
    }
    if (decompressedSize < 0) {
      // the content size is optional in the frame header
      if (maxBytes <= 0) {
        throw new CodecException("Zstandard frame does not record the decompressed size and no maximum size was given.");
      }
      decompressedSize = maxBytes;
    }
    else if (decompressedSize > Integer.MAX_VALUE) {
      throw new CodecException("Integer overflow detected when calculating decompressed size.");
    }
    byte[] output = new byte[(int) decompressedSize];
    int written;
    try {
      written = decompressor.decompress(data, inputOffset, length, output, 0, output.length);
    } 
    catch(MalformedInputException e) {
      throw new CodecException(e);
    }
    return written == output.length ? output : Arrays.copyOf(output, written);
  }
}