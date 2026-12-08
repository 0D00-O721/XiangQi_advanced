package edu.sustech.xiangqi;

import edu.sustech.xiangqi.model.*;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.*;

public class AccountStore {
    private static final Path DIR = Path.of(System.getProperty("user.home"), "XiangQi_advanced", "saves");
    private static final Path USERS = DIR.resolve("users.txt");
    private static final SecureRandom RANDOM = new SecureRandom();

    public static String register(String name, char[] password) {
        name = name.trim();
        if (!name.matches("[A-Za-z0-9_]{3,20}") || password.length < 8) return "用户名需为3-20位字母、数字或下划线，密码至少8位";
        try {
            Files.createDirectories(DIR);
            List<String> rows = Files.exists(USERS) ? Files.readAllLines(USERS) : new ArrayList<>();
            for (String row : rows) if (row.split("\\|", -1)[0].equalsIgnoreCase(name)) return "用户名已存在";
            byte[] salt = new byte[16];
            RANDOM.nextBytes(salt);
            rows.add(name + "|" + Base64.getEncoder().encodeToString(salt) + "|" + hash(password, salt));
            Files.write(USERS, rows);
            return null;
        } catch (Exception e) {
            return "账户保存失败：" + e.getMessage();
        }
    }

    public static boolean login(String name, char[] password) {
        try {
            if (!Files.exists(USERS)) return false;
            for (String row : Files.readAllLines(USERS)) {
                String[] p = row.split("\\|", -1);
                if (p.length == 3 && p[0].equalsIgnoreCase(name.trim())) return MessageDigestEqual(hash(password, Base64.getDecoder().decode(p[1])), p[2]);
            }
        } catch (Exception e) {
            return false;
        }
        return false;
    }

    public static List<String> users() {
        List<String> names = new ArrayList<>();
        try {
            if (!Files.exists(USERS)) return names;
            for (String row : Files.readAllLines(USERS)) {
                String[] p = row.split("\\|", -1);
                if (p.length == 3 && p[0].matches("[A-Za-z0-9_]{3,20}")) names.add(p[0]);
            }
        } catch (Exception e) {
        }
        return names;
    }

    private static boolean MessageDigestEqual(String a, String b) {
        return java.security.MessageDigest.isEqual(a.getBytes(java.nio.charset.StandardCharsets.UTF_8), b.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static String hash(char[] password, byte[] salt) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(password, salt, 120000, 256);
        byte[] out = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        spec.clearPassword();
        return Base64.getEncoder().encodeToString(out);
    }

    public static class GameSave {
        public Board board;
        public int rule60;
        public int ateCnt;
    }

    public static void save(String name, Board board, int rule60, int ateCnt) throws Exception {
        name = safeName(name);
        requireAccount(name);
        if (rule60 < 0 || rule60 > 120 || ateCnt < 0 || ateCnt > 30) throw new Exception("对局数据无效");
        Files.createDirectories(DIR);
        List<String> rows = new ArrayList<>();
        String turn = board.Redturn ? "R" : "B";
        for (int r = 0; r < Board.ROWS; r++) {
            StringBuilder line = new StringBuilder();
            for (int c = 0; c < Board.COLS; c++) line.append(code(board.getPieceAt(r, c)));
            rows.add(line.toString());
        }
        String body = turn + "\n" + rule60 + "\n" + ateCnt + "\n" + String.join("\n", rows);
        String data = "XQ3|" + turn + "|" + rule60 + "|" + ateCnt + "|" + digest(body) + "\n" + String.join("\n", rows) + "\n";
        Path target = DIR.resolve("game_" + name.toLowerCase(Locale.ROOT) + ".xq");
        Path temp = DIR.resolve("game_" + name.toLowerCase(Locale.ROOT) + ".tmp");
        try {
            Files.writeString(temp, data, StandardCharsets.US_ASCII, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
            try {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    public static GameSave load(String name) throws Exception {
        name = safeName(name);
        requireAccount(name);
        Path file = DIR.resolve("game_" + name.toLowerCase(Locale.ROOT) + ".xq");
        if (!Files.exists(file)) throw new Exception("当前账户没有存档");
        List<String> rows = Files.readAllLines(file, StandardCharsets.US_ASCII);
        if (rows.size() != 10 + 1) throw new Exception("存档格式无效或已损坏");
        boolean current = rows.get(0).matches("XQ3\\|[RB]\\|[0-9]{1,3}\\|[0-9]{1,2}\\|[0-9a-f]{64}");
        boolean old = rows.get(0).matches("XQ1\\|[RB]");
        if (!current && !old) throw new Exception("存档格式无效或已损坏");
        String[] meta = rows.get(0).split("\\|", -1);
        String turn = meta[1];
        int savedRule60 = current ? Integer.parseInt(meta[2]) : 0;
        int savedAteCnt = current ? Integer.parseInt(meta[3]) : 0;
        if (savedRule60 > 120 || savedAteCnt > 30) throw new Exception("存档回合数据无效");
        List<String> boardRows = rows.subList(1, rows.size());
        if (current && !rows.get(0).endsWith(digest(turn + "\n" + savedRule60 + "\n" + savedAteCnt + "\n" + String.join("\n", boardRows)))) throw new Exception("存档内容校验失败，文件可能已损坏");
        Board b = new Board();
        int[][] count = new int[2][7];
        for (int r = 0; r < Board.ROWS; r++) {
            String line = boardRows.get(r);
            if (line.length() != Board.COLS) throw new Exception("存档棋盘格式无效");
            for (int c = 0; c < Board.COLS; c++) {
                char token = line.charAt(c);
                Piece p = piece(token);
                b.setPieces(r, c, p);
                if (p != null) {
                    int side = p.isRed() ? 0 : 1;
                    int type = tokenType(token);
                    count[side][type]++;
                    int[] limits = {1, 2, 2, 2, 2, 2, 5};
                    if (count[side][type] > limits[type]) throw new Exception("存档棋子数量无效");
                }
            }
        }
        if (count[0][0] != 1 || count[1][0] != 1) throw new Exception("存档缺少将帅或棋子数量异常");
        b.Redturn = turn.equals("R");
        GameSave saved = new GameSave();
        saved.board = b;
        saved.rule60 = savedRule60;
        saved.ateCnt = savedAteCnt;
        return saved;
    }

    private static String safeName(String name) throws Exception {
        if (name == null || !name.matches("[A-Za-z0-9_]{3,20}")) throw new Exception("账户名无效");
        return name;
    }

    private static void requireAccount(String name) throws Exception {
        for (String account : users()) if (account.equalsIgnoreCase(name)) return;
        throw new Exception("当前账户无权访问该存档");
    }

    private static int tokenType(char c) {
        c = Character.toUpperCase(c);
        if (c == 'K') return 0;
        else if (c == 'A') return 1;
        else if (c == 'E') return 2;
        else if (c == 'H') return 3;
        else if (c == 'R') return 4;
        else if (c == 'C') return 5;
        else return 6;
    }

    private static String digest(String s) throws Exception {
        byte[] bytes = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.US_ASCII));
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < bytes.length; i++) out.append(String.format("%02x", bytes[i] & 255));
        return out.toString();
    }

    private static char code(Piece p) {
        if (p == null) return '.';
        String n = p.getName();
        char c = n.equals("帅") || n.equals("将") ? 'K' : n.equals("仕") || n.equals("士") ? 'A' : n.equals("相") || n.equals("象") ? 'E' : n.equals("马") ? 'H' : n.equals("车") ? 'R' : n.equals("炮") ? 'C' : 'P';
        return p.isRed() ? c : Character.toLowerCase(c);
    }

    private static Piece piece(char c) throws Exception {
        if (c == '.') return null;
        boolean red = Character.isUpperCase(c);
        c = Character.toUpperCase(c);
        if (c == 'K') return new ShuaiPiece(red);
        else if (c == 'A') return new ShiPiece(red);
        else if (c == 'E') return new XiangPiece(red);
        else if (c == 'H') return new MaPiece(red);
        else if (c == 'R') return new ChePiece(red);
        else if (c == 'C') return new PaoPiece(red);
        else if (c == 'P') return new BingPiece(red);
        else throw new Exception("存档棋子无效");
    }
}
