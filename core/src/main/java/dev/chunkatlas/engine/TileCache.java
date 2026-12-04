package dev.chunkatlas.engine;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;
import java.util.zip.Deflater;

final class TileCache {
   private static final long MAGIC = 0x4348_4154_4C41_5331L;
   private static final int VERSION = 4;
   private static final int FILE_HEAD = 16;
   private static final int LEVELS = 5;
   private static final int MAX_BLOB = 8 << 20;
   static final long LOOSE = 16L << 20;

   static final long MOST = 512L << 20;
   long limit = MOST;
   private final Path file;
   private final Object lock = new Object();
   private Store store;
   private boolean opened;
   private static final Map<Path, CountDownLatch> CLOSING = new ConcurrentHashMap<>();
   private CountDownLatch closing;
   private final AtomicLong written = new AtomicLong();

   private static final class Store {
      private static final Map<Path, Store> OPEN = new HashMap<>();
      final Path file;
      final Map<String, Entry> index = new HashMap<>();
      FileChannel channel;
      long uses;
      long garbage;
      long compacted;
      private boolean read;
      private int users;

      private Store(Path file) {
         this.file = file;
      }

      private static Path name(Path file) {
         return file.toAbsolutePath().normalize();
      }

      static boolean isOpen(Path file) {
         synchronized (OPEN) {
            return OPEN.containsKey(name(file));
         }
      }

      static Store of(Path file) {
         Store s;
         synchronized (OPEN) {
            s = OPEN.computeIfAbsent(name(file), k -> new Store(file));
            s.users++;
         }

         synchronized (s) {
            if (!s.read) {
               s.read = true;
               try {
                  s.open();
               } catch (IOException | RuntimeException e) {
                  s.close();
               }
            }

            if (s.channel != null) {
               return s;
            }
         }

         s.leave();
         return null;
      }

      void leave() {
         synchronized (OPEN) {
            if (--this.users > 0) {
               return;
            }

            OPEN.remove(name(this.file));
            synchronized (this) {
               this.close();
            }
         }
      }

      private void close() {
         if (this.channel != null) {
            try {
               this.channel.close();
            } catch (IOException ignored) {
            }

            this.channel = null;
         }
      }

      private void open() throws IOException {
         Files.createDirectories(this.file.getParent());
         this.channel = FileChannel.open(this.file, StandardOpenOption.CREATE, StandardOpenOption.READ, StandardOpenOption.WRITE);
         long end = this.channel.size();
         if (end < FILE_HEAD || !this.headerOk()) {
            this.channel.truncate(0L);
            ByteBuffer head = ByteBuffer.allocate(FILE_HEAD);
            head.putLong(MAGIC).putInt(VERSION).putInt(0).flip();
            write(this.channel, head, 0L);
            return;
         }

         long at = FILE_HEAD;
         ByteBuffer len = ByteBuffer.allocate(4);
         while (at + 4 <= end) {
            len.clear();
            read(this.channel, len, at);
            int length = len.flip().getInt();
            if (length <= 0 || at + 4 + length > end) {
               break;
            }

            ByteBuffer head = ByteBuffer.allocate(Math.min(length, 512));
            read(this.channel, head, at + 4);
            head.flip();
            Entry e = this.readHead(head, at + 4, length);
            if (e == null) {
               break;
            }

            Entry old = this.index.put(this.lastKey, e);
            if (old != null) {
               this.garbage += old.size();
            }

            at += 4 + length;
         }

         if (at < end) {
            this.channel.truncate(at);
         }
      }

      private boolean headerOk() throws IOException {
         ByteBuffer head = ByteBuffer.allocate(FILE_HEAD);
         read(this.channel, head, 0L);
         head.flip();
         return head.getLong() == MAGIC && head.getInt() == VERSION;
      }

      private String lastKey;

      private Entry readHead(ByteBuffer b, long start, int length) {
         try {
            int dimLength = b.getShort() & 0xFFFF;
            byte[] dim = new byte[dimLength];
            b.get(dim);
            int rx = b.getInt();
            int rz = b.getInt();
            long content = b.getLong();
            long air = b.getLong();
            long used = b.getLong();
            long stamp = b.getLong();
            int look = b.getInt();
            int[] lengths = new int[LEVELS + 1];
            long total = 0L;
            for (int i = 0; i <= LEVELS; i++) {
               lengths[i] = b.getInt();
               if (lengths[i] < 0 || lengths[i] > MAX_BLOB) {
                  return null;
               }

               total += lengths[i];
            }

            long data = start + b.position();
            if (data + total > start + length) {
               return null;
            }

            this.lastKey = key(new String(dim, StandardCharsets.UTF_8), rx, rz, look);
            used = used < 0L || used > 1L << 48 ? 0L : used;
            this.uses = Math.max(this.uses, used);
            return new Entry(stamp, content, air, look, lengths, data, used, length + 4);
         } catch (RuntimeException e) {
            return null;
         }
      }

      Entry touch(String key) {
         Entry e = this.index.get(key);
         if (e != null && e.used() < this.uses) {
            e = new Entry(e.stamp(), e.content(), e.air(), e.look(), e.lengths(), e.data(), ++this.uses, e.size());
            this.index.put(key, e);
            try {
               write(this.channel, ByteBuffer.allocate(8).putLong(0, e.used()), stampAt(e) - 8L);
            } catch (IOException ignored) {
            }
         }

         return e;
      }

      Map<String, Entry> within(long limit) {
         long total = FILE_HEAD;
         for (Entry e : this.index.values()) {
            total += e.size();
         }

         if (total <= limit) {
            return this.index;
         }

         Map<String, Entry> keep = new HashMap<>(this.index);
         List<Map.Entry<String, Entry>> oldest = new ArrayList<>(this.index.entrySet());
         oldest.removeIf(kv -> always(kv.getKey()));
         oldest.sort(Comparator.comparingLong(kv -> kv.getValue().used()));
         for (int i = 0; i < oldest.size() - 1 && total > limit / 4 * 3; i++) {
            total -= oldest.get(i).getValue().size();
            keep.remove(oldest.get(i).getKey());
         }

         return keep;
      }

      synchronized void clear() {
         Map<String, Entry> keep = new HashMap<>(this.index);
         keep.keySet().removeIf(k -> !always(k));
         try {
            this.compact(keep);
         } catch (IOException | RuntimeException e) {
            this.index.clear();
            try {
               this.channel.truncate(FILE_HEAD);
            } catch (IOException | RuntimeException x) {
               this.close();
            }
         }
      }

      static void clear(Path file) {
         Store s = of(file);
         if (s != null) {
            s.clear();
            s.leave();
         }

         synchronized (OPEN) {
            try {
               if (!OPEN.containsKey(name(file)) && (s == null || s.index.isEmpty())) {
                  Files.deleteIfExists(file);
               }
            } catch (IOException ignored) {
            }
         }
      }

      void compact(Map<String, Entry> keep) throws IOException {
         Path temp = this.file.resolveSibling(this.file.getFileName() + ".tmp");
         Map<String, Entry> moved = new HashMap<>();
         try (FileChannel out = FileChannel.open(temp, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
            ByteBuffer head = ByteBuffer.allocate(FILE_HEAD);
            head.putLong(MAGIC).putInt(VERSION).putInt(0).flip();
            write(out, head, 0L);
            long at = FILE_HEAD;
            for (Map.Entry<String, Entry> kv : keep.entrySet()) {
               Entry e = kv.getValue();
               String[] parts = kv.getKey().split("\\|");
               byte[] dim = parts[0].getBytes(StandardCharsets.UTF_8);
               long dataLength = offset(e, LEVELS + 1);
               byte[] blobs = new byte[(int)dataLength];
               read(this.channel, ByteBuffer.wrap(blobs), e.data());
               ByteArrayOutputStream rec = new ByteArrayOutputStream(blobs.length + 96);
               DataOutputStream d = new DataOutputStream(rec);
               d.writeInt(0);
               d.writeShort(dim.length);
               d.write(dim);
               d.writeInt(Integer.parseInt(parts[1]));
               d.writeInt(Integer.parseInt(parts[2]));
               d.writeLong(e.content());
               d.writeLong(e.air());
               d.writeLong(e.used());
               d.writeLong(e.stamp());
               d.writeInt(e.look());
               for (int l : e.lengths()) {
                  d.writeInt(l);
               }

               int headLength = rec.size() - 4;
               d.write(blobs);
               byte[] record = rec.toByteArray();
               ByteBuffer.wrap(record).putInt(0, record.length - 4);
               write(out, ByteBuffer.wrap(record), at);
               moved.put(kv.getKey(), new Entry(e.stamp(), e.content(), e.air(), e.look(), e.lengths(), at + 4 + headLength, e.used(), record.length));
               at += record.length;
            }
         }

         this.channel.close();
         Files.move(temp, this.file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
         this.channel = FileChannel.open(this.file, StandardOpenOption.READ, StandardOpenOption.WRITE);
         this.index.clear();
         this.index.putAll(moved);
         this.garbage = 0L;
         this.compacted = this.channel.size();
      }
   }

   private record Entry(long stamp, long content, long air, int look, int[] lengths, long data, long used, int size) {
   }

   TileCache(Path home, Path worldReal) {
      this.file = home == null ? null : root(home).resolve(worldKey(worldReal) + ".atlas");
      if (home != null) {
         Path old = root(home).resolve(worldKey(worldReal));
         if (Files.isDirectory(old, LinkOption.NOFOLLOW_LINKS)) {
            Background.start(() -> deleteTree(old));
         }
      }
   }

   static String worldKey(Path worldReal) {
      return sha(worldReal.toString()).substring(0, 20);
   }

   static Path root(Path home) {
      return home.resolve("cache");
   }

   private static String sha(String text) {
      try {
         StringBuilder sb = new StringBuilder();
         for (byte b : MessageDigest.getInstance("SHA-1").digest(text.getBytes(StandardCharsets.UTF_8))) {
            sb.append(Character.forDigit(b >> 4 & 15, 16)).append(Character.forDigit(b & 15, 16));
         }

         return sb.toString();
      } catch (NoSuchAlgorithmException e) {
         throw new IllegalStateException(e);
      }
   }

   private static String key(String dimension, int rx, int rz, int look) {
      return dimension + '|' + rx + '|' + rz + '|' + look;
   }

   private static int look(String coloursId) {
      return (coloursId + "|shader" + Shader.VERSION).hashCode();
   }

   private Store open() {
      synchronized (this.lock) {
         if (this.opened || this.file == null) {
            return this.store;
         }

         this.opened = true;
         try {
            CountDownLatch other = CLOSING.get(this.file);
            if (other == null || other.await(20L, TimeUnit.SECONDS)) {
               this.store = Store.of(this.file);
            }
         } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
         }

         return this.store;
      }
   }

   private static boolean always(String key) {
      return key.endsWith("|" + look(WorldMap.AIR));
   }

   record Painted(int[] argb, byte[] seen, boolean current, long content, long air, byte[] packedLike) {
      long[] like(int many) throws IOException {
         byte[] raw = Packed.inflate(this.packedLike, 0, this.packedLike.length, 1 << 20);
         if (raw.length != many * 8) {
            return null;
         }

         long[] out = new long[many];
         ByteBuffer.wrap(raw).asLongBuffer().get(out);
         return out;
      }
   }

   Painted loadPainted(String dimension, int rx, int rz, long stamp, String id, int level) {
      Store s = this.open();
      if (s == null) {
         return null;
      }

      Entry e;
      FileChannel ch;
      synchronized (s) {
         e = s.touch(key(dimension, rx, rz, look(level < 0 ? id + "-2x" : id)));
         ch = s.channel;
      }

      if (e == null) {
         return null;
      }

      try {
         int part = Math.max(0, level);
         int side = Tile.side(level);
         byte[] packed = new byte[e.lengths()[part]];
         read(ch, ByteBuffer.wrap(packed), e.data() + offset(e, part));
         byte[] raw = Packed.inflate(packed, 0, packed.length, side * side * 4 + 16);
         if (raw.length != side * side * 4) {
            return null;
         }

         ByteBuffer more = ByteBuffer.allocate(e.lengths()[LEVELS]);
         read(ch, more, e.data() + offset(e, LEVELS));
         more.flip();
         byte[] near = next(more);
         byte[] far = next(more);
         byte[] seen = level < 2 ? near : far;
         return new Painted(unpack(raw), seen.length == 0 ? null : seen, e.stamp() == stamp, e.content(), e.air(), next(more));
      } catch (IOException | RuntimeException ex) {
         return null;
      }
   }

   record Mask(int[] motion) {
   }

   private static int maskLook(String id, int level) {
      return look(id + (level < 0 ? "-2x" : "") + "-motion" + Motion.VERSION);
   }

   Mask loadMask(String dimension, int rx, int rz, long content, String id, int level) {
      Store s = this.open();
      if (s == null) {
         return null;
      }

      Entry e;
      FileChannel ch;
      synchronized (s) {
         e = s.touch(key(dimension, rx, rz, maskLook(id, level)));
         ch = s.channel;
      }

      if (e == null || e.content() != content) {
         return null;
      }

      int length = e.lengths()[0];
      if (length == 0) {
         return new Mask(null);
      }

      try {
         byte[] packed = new byte[length];
         read(ch, ByteBuffer.wrap(packed), e.data());
         int n = Tile.side(level) * Tile.side(level);
         byte[] raw = Packed.inflate(packed, 0, length, n * 4 + 16);
         if (raw.length != n * 4) {
            return null;
         }

         int[] out = new int[n];
         for (int i = 0; i < n; i++) {
            out[i] = raw[i] & 255 | (raw[n + i] & 255) << 8 | (raw[n * 2 + i] & 255) << 16 | raw[n * 3 + i] << 24;
         }

         return new Mask(out);
      } catch (IOException | RuntimeException ex) {
         return null;
      }
   }

   void storeMask(String dimension, int rx, int rz, long content, String id, int level, int[] motion) {
      if (this.file == null) {
         return;
      }

      try {
         byte[][] blobs = new byte[LEVELS + 1][0];
         if (motion != null) {
            int n = motion.length;
            byte[] raw = new byte[n * 4];
            for (int i = 0; i < n; i++) {
               raw[i] = (byte)motion[i];
               raw[n + i] = (byte)(motion[i] >> 8);
               raw[n * 2 + i] = (byte)(motion[i] >> 16);
               raw[n * 3 + i] = (byte)(motion[i] >> 24);
            }

            blobs[0] = deflate(raw, 1);
         }

         this.add(dimension, rx, rz, 0L, content, 0L, maskLook(id, level), blobs);
      } catch (IOException | RuntimeException ignored) {
      }
   }

   private static int liveLook(String id, int level) {
      return look(id + (level < 0 ? "-2x" : "") + "-live" + LiveLand.VERSION);
   }

   LiveLand loadLive(String dimension, int rx, int rz, long content, String id, int level) {
      Store s = this.open();
      if (s == null) {
         return null;
      }

      Entry e;
      FileChannel ch;
      synchronized (s) {
         e = s.touch(key(dimension, rx, rz, liveLook(id, level)));
         ch = s.channel;
      }

      int part = Math.max(0, level);
      if (e == null || e.content() != content || e.lengths()[part] == 0) {
         return null;
      }

      try {
         byte[] packed = new byte[e.lengths()[part]];
         read(ch, ByteBuffer.wrap(packed), e.data() + offset(e, part));
         return LiveLand.read(Packed.inflate(packed, 0, packed.length, 16 << 20), Tile.side(level) * Tile.side(level));
      } catch (IOException | RuntimeException ex) {
         return null;
      }
   }

   void storeLive(String dimension, int rx, int rz, long content, String id, LiveLand[] levels) {
      if (this.file == null) {
         return;
      }

      try {
         byte[][] blobs = new byte[LEVELS + 1][0];
         for (int i = 0; i < levels.length; i++) {
            blobs[i] = deflate(levels[i].write(), 1);
         }

         this.add(dimension, rx, rz, 0L, content, 0L, liveLook(id, levels.length == 1 ? -1 : 0), blobs);
      } catch (IOException | RuntimeException ignored) {
      }
   }

   private static byte[] next(ByteBuffer from) {
      byte[] b = new byte[from.getInt()];
      from.get(b);
      return b;
   }

   boolean storePainted(
      String dimension, int rx, int rz, long stamp, long content, long air, String id, int[][] levels, byte[] near, byte[] far, long[] like
   ) {
      if (this.file == null) {
         return false;
      }

      try {
         byte[][] blobs = new byte[LEVELS + 1][0];
         for (int i = 0; i < levels.length; i++) {
            blobs[i] = deflate(pack(levels[i]), 1);
         }

         ByteArrayOutputStream more = new ByteArrayOutputStream(65536);
         DataOutputStream d = new DataOutputStream(more);
         ByteBuffer land = ByteBuffer.allocate(like.length * 8);
         land.asLongBuffer().put(like);
         for (byte[] b : new byte[][]{near, far, deflate(land.array(), 1)}) {
            d.writeInt(b == null ? 0 : b.length);
            d.write(b == null ? new byte[0] : b);
         }

         blobs[LEVELS] = more.toByteArray();
         return this.add(dimension, rx, rz, stamp, content, air, look(levels.length == 1 ? id + "-2x" : id), blobs);
      } catch (IOException | RuntimeException ignored) {
         return false;
      }
   }

   boolean store(String dimension, int rx, int rz, String name, byte[] data) {
      if (this.file == null) {
         return false;
      }

      try {
         byte[][] blobs = new byte[LEVELS + 1][0];
         blobs[LEVELS] = deflate(data, 1);
         return this.add(dimension, rx, rz, 0L, 0L, 0L, look(name), blobs);
      } catch (IOException | RuntimeException ignored) {
         return false;
      }
   }

   byte[] load(String dimension, int rx, int rz, String name) {
      Store s = this.open();
      if (s == null) {
         return null;
      }

      Entry e;
      FileChannel ch;
      synchronized (s) {
         e = s.touch(key(dimension, rx, rz, look(name)));
         ch = s.channel;
      }

      if (e == null) {
         return null;
      }

      try {
         byte[] packed = new byte[e.lengths()[LEVELS]];
         read(ch, ByteBuffer.wrap(packed), e.data() + offset(e, LEVELS));
         return Packed.inflate(packed, 0, packed.length, 1 << 22);
      } catch (IOException | RuntimeException ex) {
         return null;
      }
   }

   void restamp(String dimension, int rx, int rz, String id, int level, long content, long stamp) {
      Store s = this.open();
      if (s == null) {
         return;
      }

      synchronized (s) {
         String key = key(dimension, rx, rz, look(level < 0 ? id + "-2x" : id));
         Entry e = s.index.get(key);
         if (e == null || e.content() != content || e.stamp() == stamp) {
            return;
         }

         try {
            write(s.channel, ByteBuffer.allocate(8).putLong(0, stamp), stampAt(e));
            s.index.put(key, new Entry(stamp, e.content(), e.air(), e.look(), e.lengths(), e.data(), e.used(), e.size()));
         } catch (IOException ignored) {
         }
      }
   }

   private static long stampAt(Entry e) {
      return e.data() - (LEVELS + 1) * 4 - 4 - 8;
   }

   private static long offset(Entry e, int part) {
      long n = 0L;
      for (int i = 0; i < part; i++) {
         n += e.lengths()[i];
      }

      return n;
   }

   private boolean add(String dimension, int rx, int rz, long stamp, long content, long air, int look, byte[][] blobs) throws IOException {
      byte[] dim = dimension.getBytes(StandardCharsets.UTF_8);
      ByteArrayOutputStream out = new ByteArrayOutputStream(65536);
      DataOutputStream d = new DataOutputStream(out);
      d.writeInt(0);
      d.writeShort(dim.length);
      d.write(dim);
      d.writeInt(rx);
      d.writeInt(rz);
      d.writeLong(content);
      d.writeLong(air);
      d.writeLong(0L);
      d.writeLong(stamp);
      d.writeInt(look);
      for (byte[] blob : blobs) {
         d.writeInt(blob.length);
      }

      int headLength = out.size() - 4;
      for (byte[] blob : blobs) {
         d.write(blob);
      }

      byte[] record = out.toByteArray();
      ByteBuffer.wrap(record).putInt(0, record.length - 4);
      int[] lengths = new int[LEVELS + 1];
      for (int i = 0; i <= LEVELS; i++) {
         lengths[i] = blobs[i].length;
      }

      Store s = this.open();
      if (s == null) {
         return false;
      }

      synchronized (s) {
         if (s.channel == null) {
            return false;
         }

         long at = s.channel.size();
         Entry e = new Entry(stamp, content, air, look, lengths, at + 4 + headLength, ++s.uses, record.length);
         ByteBuffer.wrap(record).putLong((int)(stampAt(e) - 8L - at), e.used());
         write(s.channel, ByteBuffer.wrap(record), at);
         this.written.addAndGet(record.length);
         Entry old = s.index.put(key(dimension, rx, rz, look), e);
         if (old != null) {
            s.garbage += old.size();
         }

         if (s.garbage > LOOSE && s.garbage * 3 > s.channel.size() || s.channel.size() > Math.max(this.limit, s.compacted + this.limit / 8L)) {
            s.compact(s.within(this.limit));
         }

         return true;
      }
   }

   void compact() throws IOException {
      Store s = this.open();
      synchronized (s) {
         s.compact(s.within(this.limit));
      }
   }

   void close() {
      synchronized (this.lock) {
         if (this.store != null) {
            this.store.leave();
            this.store = null;
         }

         this.opened = true;
         if (this.closing != null) {
            CLOSING.remove(this.file, this.closing);
            this.closing.countDown();
            this.closing = null;
         }
      }
   }

   void closing() {
      synchronized (this.lock) {
         if (this.file != null && this.closing == null) {
            this.closing = new CountDownLatch(1);
            CLOSING.put(this.file, this.closing);
         }
      }
   }

   long written() {
      return this.written.get();
   }

   void clear() {
      Store s = this.open();
      if (s != null) {
         s.clear();
      }
   }

   static long size(Path home, Path worldReal) {
      try {
         Path f = root(home).resolve(worldKey(worldReal) + ".atlas");
         return Files.isRegularFile(f, LinkOption.NOFOLLOW_LINKS) ? Files.size(f) : 0L;
      } catch (IOException | RuntimeException e) {
         return 0L;
      }
   }

   static void deleteFiles(Path home, Path worldReal, Path keepReal) {
      Path root = root(home);
      String keep = keepReal == null ? null : worldKey(keepReal) + ".atlas";
      if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) {
         return;
      }

      if (worldReal != null) {
         Path file = root.resolve(worldKey(worldReal) + ".atlas");
         if (Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
            Store.clear(file);
         }

         return;
      }

      try (Stream<Path> list = Files.list(root)) {
         for (Path p : (Iterable<Path>) list::iterator) {
            String name = p.getFileName().toString();
            if (name.endsWith(".atlas") && !name.equals(keep) && Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)) {
               Store.clear(p);
            }
         }
      } catch (IOException | RuntimeException ignored) {
      }
   }

   private static byte[] pack(int[] argb) {
      ByteBuffer b = ByteBuffer.allocate(argb.length * 4);
      b.asIntBuffer().put(argb);
      return b.array();
   }

   private static int[] unpack(byte[] raw) {
      int[] out = new int[raw.length / 4];
      ByteBuffer.wrap(raw).asIntBuffer().get(out);
      return out;
   }

   private static byte[] deflate(byte[] raw, int strength) {
      Deflater d = new Deflater(strength);
      try {
         d.setInput(raw);
         d.finish();
         ByteArrayOutputStream out = new ByteArrayOutputStream(raw.length / 6 + 64);
         byte[] buf = new byte[16384];
         while (!d.finished()) {
            out.write(buf, 0, d.deflate(buf));
         }

         return out.toByteArray();
      } finally {
         d.end();
      }
   }

   private static void read(FileChannel ch, ByteBuffer b, long at) throws IOException {
      while (b.hasRemaining()) {
         if (ch.read(b, at + b.position()) < 0) {
            throw new IOException("short cache file");
         }
      }
   }

   private static void write(FileChannel ch, ByteBuffer b, long at) throws IOException {
      while (b.hasRemaining()) {
         ch.write(b, at + b.position());
      }
   }

   private static void deleteTree(Path dir) {
      try (Stream<Path> walk = Files.walk(dir)) {
         List<Path> all = walk.sorted(Comparator.reverseOrder()).toList();
         for (Path p : all) {
            Files.deleteIfExists(p);
         }
      } catch (IOException | RuntimeException ignored) {
      }
   }

   static long size(Path home) {
      if (home == null || !Files.isDirectory(root(home))) {
         return 0L;
      }

      long total = 0L;
      try (Stream<Path> walk = Files.walk(root(home))) {
         for (Path p : (Iterable<Path>) walk::iterator) {
            if (Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)) {
               try {
                  total += Files.size(p);
               } catch (IOException ignored) {
               }
            }
         }
      } catch (IOException | RuntimeException ignored) {
      }

      return total;
   }

   static void prune(Path home, long budget) {
      if (home == null) {
         return;
      }

      Path root = root(home);
      if (!Files.isDirectory(root)) {
         return;
      }

      record Item(Path file, long size, long time) {
      }

      List<Item> all = new ArrayList<>();
      long total = 0L;
      boolean playing = false;
      try (Stream<Path> list = Files.list(root)) {
         for (Path p : (Iterable<Path>) list::iterator) {
            if (p.getFileName().toString().endsWith(".atlas") && Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)) {
               long size = Files.size(p);
               total += size;
               if (Store.isOpen(p)) {
                  playing = true;
               } else {
                  all.add(new Item(p, size, Files.getLastModifiedTime(p).toMillis()));
               }
            }
         }
      } catch (IOException | RuntimeException e) {
         return;
      }

      all.sort(Comparator.comparingLong(Item::time));
      for (int i = 0; i < all.size() - (playing ? 0 : 1) && total > budget; i++) {
         try {
            Files.deleteIfExists(all.get(i).file());
            total -= all.get(i).size();
         } catch (IOException ignored) {
         }
      }
   }
}
