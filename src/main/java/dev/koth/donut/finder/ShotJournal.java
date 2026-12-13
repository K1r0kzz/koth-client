package dev.koth.donut.finder;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Map;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * Player Bypass's fingerprint file: a header (magic, version, server address) then a log of put / delete records, each
 * put holding one chunk's fingerprint deflated. It is compacted (rewritten with only the live chunks) when it grows.
 * A file for another server, or a broken one, is dropped; a log cut off at the end is trimmed to its last whole record.
 */
public final class ShotJournal {
  private static final int MAGIC = 0x50425631; // "PBV1"
  private static final int VERSION = 1;
  private static final int MAX_RECORD = 8 * 1024 * 1024;
  private static final int MAX_SECTIONS = 64;
  private static final int SECTION_CELLS = 4096;

  private final File file;
  private final File tmp;
  private final String host;
  private DataOutputStream out;
  private boolean open;

  public ShotJournal(File file, String host) {
    this.file = file;
    this.tmp = new File(file.getParentFile(), file.getName() + ".tmp");
    this.host = host;
  }

  public long size() {
    return file.length();
  }

  public void flush() throws IOException {
    if (open) out.flush();
  }

  public void close() throws IOException {
    if (!open) return;
    out.flush();
    out.close();
    open = false;
  }

  public void open() throws IOException {
    if (open) return;
    boolean fresh = !file.exists() || file.length() == 0;
    out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(file, true), 65536));
    if (fresh) writeHeader(out);
    open = true;
  }

  /** Rewrites the file with only the chunks the store still covers. */
  public void compact(ShotStore store) throws IOException {
    close();
    try (DataOutputStream copy = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(tmp), 65536))) {
      writeHeader(copy);
      for (Map.Entry<Long, int[][]> entry : store.shotEntries()) {
        int[][] shot = entry.getValue();
        if (shot == null || !store.covered().contains(entry.getKey())) continue;
        writePut(copy, entry.getKey(), shot);
      }
    }
    try {
      Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    } catch (AtomicMoveNotSupportedException unsupported) {
      Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }
    open();
  }

  public void appendPut(long key, int[][] shot) throws IOException {
    if (!open) open();
    writePut(out, key, shot);
  }

  public void appendDelete(long key) throws IOException {
    if (!open) open();
    out.writeByte(JournalEntry.DELETE);
    out.writeLong(key);
  }

  public void deleteStaleTmp() {
    if (tmp.exists()) tmp.delete();
  }

  /** Loads the file into the store. A file for another server or with a bad header is deleted. */
  public void loadOrReset(ShotStore store) throws IOException {
    if (!file.exists()) return;
    boolean drop = false;
    long good = -1;
    try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(file.toPath()), 65536))) {
      if (file.length() < 10 || in.readInt() != MAGIC || in.readInt() != VERSION || !host.equals(in.readUTF())) {
        drop = true;
      } else {
        // Header: two ints and the UTF string (2-byte length + its modified-UTF-8 bytes).
        good = 8 + 2 + utfLength(host);
        while (true) {
          int op = in.read();
          if (op < 0) break;
          if (op == JournalEntry.PUT) {
            long key = in.readLong();
            int length = in.readInt();
            if (length < 0 || length > MAX_RECORD) throw new IOException("bad put");
            byte[] data = new byte[length];
            in.readFully(data);
            store.loadShot(key, decodeShot(data));
            good += 1 + 8 + 4 + length;
          } else if (op == JournalEntry.DELETE) {
            store.removeShot(in.readLong());
            good += 1 + 8;
          } else {
            throw new IOException("bad op");
          }
        }
      }
    } catch (IOException | IllegalArgumentException broken) {
      // Cut off or corrupt: keep every whole record read so far.
      if (good < 0) drop = true;
      else trim(good);
    }
    if (drop && file.exists()) file.delete();
  }

  /** Cuts a broken tail off the file, keeping every whole record before it. */
  private void trim(long length) throws IOException {
    try (FileChannel channel = FileChannel.open(file.toPath(), StandardOpenOption.WRITE)) {
      channel.truncate(length);
    }
  }

  private static int utfLength(String text) {
    int length = 0;
    for (int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      length += c >= 0x0001 && c <= 0x007F ? 1 : c > 0x07FF ? 3 : 2;
    }
    return length;
  }

  private void writeHeader(DataOutputStream stream) throws IOException {
    stream.writeInt(MAGIC);
    stream.writeInt(VERSION);
    stream.writeUTF(host);
  }

  private static void writePut(DataOutputStream stream, long key, int[][] shot) throws IOException {
    byte[] data = encodeShot(shot);
    stream.writeByte(JournalEntry.PUT);
    stream.writeLong(key);
    stream.writeInt(data.length);
    stream.write(data);
  }

  private static byte[] encodeShot(int[][] shot) {
    ByteArrayOutputStream raw = new ByteArrayOutputStream(8192);
    try (DataOutputStream data = new DataOutputStream(raw)) {
      data.writeInt(shot.length);
      for (int[] section : shot) {
        if (section == null) {
          data.writeInt(0);
          continue;
        }
        data.writeInt(section.length);
        for (int id : section) data.writeInt(id);
      }
    } catch (IOException impossible) {
      throw new IllegalStateException(impossible);
    }
    Deflater deflater = new Deflater(Deflater.DEFAULT_COMPRESSION);
    try {
      deflater.setInput(raw.toByteArray());
      deflater.finish();
      ByteArrayOutputStream packed = new ByteArrayOutputStream(Math.max(64, raw.size() / 2));
      byte[] buffer = new byte[8192];
      while (!deflater.finished()) packed.write(buffer, 0, deflater.deflate(buffer));
      return packed.toByteArray();
    } finally {
      deflater.end();
    }
  }

  private static int[][] decodeShot(byte[] packed) throws IOException {
    Inflater inflater = new Inflater();
    ByteArrayOutputStream raw = new ByteArrayOutputStream(packed.length * 3);
    try {
      inflater.setInput(packed);
      byte[] buffer = new byte[8192];
      while (!inflater.finished()) {
        int n = inflater.inflate(buffer);
        if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) throw new IOException("shot stream cut");
        raw.write(buffer, 0, n);
      }
    } catch (DataFormatException corrupt) {
      throw new IOException("shot corrupt", corrupt);
    } finally {
      inflater.end();
    }
    DataInputStream data = new DataInputStream(new ByteArrayInputStream(raw.toByteArray()));
    int sections = data.readInt();
    if (sections < 0 || sections > MAX_SECTIONS) throw new IOException("bad rows");
    int[][] shot = new int[sections][];
    for (int i = 0; i < sections; i++) {
      int cells = data.readInt();
      if (cells == 0) continue;
      if (cells < 0 || cells > SECTION_CELLS) throw new IOException("bad row");
      int[] section = new int[cells];
      for (int c = 0; c < cells; c++) section[c] = data.readInt();
      shot[i] = section;
    }
    return shot;
  }
}
