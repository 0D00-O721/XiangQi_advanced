package edu.sustech.xiangqi;

import edu.sustech.xiangqi.model.*;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.file.*;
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

    public static void save(String name, Board board) throws Exception {
        Files.createDirectories(DIR);
        List<String> rows = new ArrayList<>();
        rows.add("XQ1|" + (board.Redturn ? "R" : "B"));
        for (int r = 0; r < Board.ROWS; r++) {
            StringBuilder line = new StringBuilder();
            for (int c = 0; c < Board.COLS; c++) line.append(code(board.getPieceAt(r, c)));
            rows.add(line.toString());
        }
        Files.write(DIR.resolve("game_" + name.toLowerCase(Locale.ROOT) + ".xq"), rows);
    }

    public static Board load(String name) throws Exception {
        List<String> rows = Files.readAllLines(DIR.resolve("game_" + name.toLowerCase(Locale.ROOT) + ".xq"));
        if (rows.size() != 11 || !rows.get(0).matches("XQ1\\|[RB]")) throw new Exception("存档格式无效");
        Board b = new Board();
        for (int r = 0; r < Board.ROWS; r++) {
            String line = rows.get(r + 1);
            if (line.length() != Board.COLS) throw new Exception("存档格式无效");
            for (int c = 0; c < Board.COLS; c++) b.setPieces(r, c, piece(line.charAt(c)));
        }
        b.Redturn = rows.get(0).endsWith("R");
        return b;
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
