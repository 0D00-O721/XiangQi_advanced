package edu.sustech.xiangqi;

import edu.sustech.xiangqi.model.*;

import java.util.*;
import java.security.MessageDigest;
import java.security.SecureRandom;
import javax.crypto.SecretKeyFactory;
import java.nio.file.*;
import javax.crypto.spec.PBEKeySpec;
import java.nio.charset.StandardCharsets;

public class AccountStore {
    private static final SecureRandom rand = new SecureRandom();
    private static final Path User_Dir = Path.of(System.getProperty("user.home"), "XiangQi_advanced", "saves");
    private static final Path USERSTXT = User_Dir.resolve("users.txt");

    private static String digest(String s) throws Exception {
        byte[] bytes = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.US_ASCII));
        StringBuilder out = new StringBuilder();
        for (int j = 0; j < bytes.length; j++) {
            out.append(String.format("%02x", bytes[j] & 255));
        }
        return out.toString();
    }

    private static String hash(char[] password, byte[] salt) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(password, salt, 120000, 256);
        byte[] out = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        spec.clearPassword();
        return Base64.getEncoder().encodeToString(out);
    }

    public static boolean login(String name0, char[] pass) {
        if (!Files.exists(USERSTXT)) return false;
        try {
            for (String r : Files.readAllLines(USERSTXT)) {
                String[] p = r.split("\\|", -1);
                if (p.length == 3 && p[0].equalsIgnoreCase(name0)) {
                    return hash(pass, Base64.getDecoder().decode(p[1])).equals(p[2]);
                }
            }
        } catch (Exception e) {
            return false;
        }
        return false;
    }

    public static List<String> users() {
        List<String> names = new ArrayList<>();
        try {
            if (!Files.exists(USERSTXT)) {
                return names;
            }
            for (String row : Files.readAllLines(USERSTXT)) {
                String[] p = row.split("\\|", -1);
                if (p.length == 3 && p[0].matches("[A-Za-z0-9_]{3,20}")) {
                    names.add(p[0]);
                }
            }
        } catch (Exception err) {
        }
        return names;
    }

    public static byte[] getnewSalt() {
        byte[] salt = new byte[16];
        rand.nextBytes(salt);
        return salt;
    }

    public static String register(String name0, char[] pass) {
        name0 = name0.trim();
        if (pass.length < 8 || !name0.matches("[A-Za-z0-9_]{3,20}")) {
            return "用户名要求:3-20位，密码至少8位";
        }
        try {
            Files.createDirectories(User_Dir);
            List<String> rows = Files.exists(USERSTXT) ? Files.readAllLines(USERSTXT) : new ArrayList<>();
            for (String user : rows) {
                if (user.split("\\|", -1)[0].equalsIgnoreCase(name0)) {
                    return "用户名已存在";
                }
            }
            byte[] st = getnewSalt();
            rows.add(name0 + "|" + Base64.getEncoder().encodeToString(st) + "|" + hash(pass, st));//Name|Salt|Hash()
            Files.write(USERSTXT, rows);
            return null;
        } catch (Exception err) {
            return "账户保存失败：" + err.getMessage();
        }
    }

    public static class GameSave {
        public Board board;
        public int ateCnt;
        public int rulefor60;//120步规则
    }

    private static void haveAccount(String name) throws Exception {
        for (String user : users()) {
            if (user.equalsIgnoreCase(name)) return;
        }
        throw new Exception("Denied: 账户无权限");
    }

    public static void save(String name, Board board, int rulefor60, int ateCnt) throws Exception {
        haveAccount(name);
        if (rulefor60 < 0 || rulefor60 > 120 || ateCnt < 0 || ateCnt > 30) throw new Exception("对局数据无效");
        Files.createDirectories(User_Dir);
        List<String> rows = new ArrayList<>();
        String turn = board.Redturn ? "R" : "B";
        for (int x = 0; x < Board.ROWS; x++) {
            String line1 = "";
            for (int y = 0; y < Board.COLS; y++) {
                line1 += code(board.getPieceAt(x, y));
            }
            rows.add(line1);
        }
        String mainct = String.join("\n", turn, String.valueOf(rulefor60), String.valueOf(ateCnt), String.join("\n", rows));
        String XQdata = "XQ3|" + turn + "|" + rulefor60 + "|" + ateCnt + "|" + digest(mainct) + "\n" + String.join("\n", rows) + "\n";
        Path finalp = User_Dir.resolve("game_" + name.toLowerCase() + ".xqdata");
        Files.writeString(finalp, XQdata, StandardCharsets.US_ASCII);
    }

    public static GameSave load(String name) throws Exception {
        //Check 0
        haveAccount(name);
        Path file = User_Dir.resolve("game_" + name.toLowerCase() + ".xqdata");
        if (!Files.exists(file)) throw new Exception("当前账户没有存档");
        List<String> rows = Files.readAllLines(file, StandardCharsets.US_ASCII);
        if (rows.size() != 11) throw new Exception("存档格式无效或已损坏");
        boolean current = rows.get(0).matches("XQ3\\|[RB]\\|[0-9]{1,3}\\|[0-9]{1,2}\\|[0-9a-f]{64}");
        //boolean old=rows.get(0).matches("XQ1\\|[RB]");
        if (!current/*&& !old*/) throw new Exception("存档格式无效或已损坏");
        String[] l0 = rows.get(0).split("\\|", -1);
        String turnnow = l0[1];
        int sRulefor60 = current ? Integer.parseInt(l0[2]) : 0;
        int sAteCnt = current ? Integer.parseInt(l0[3]) : 0;
        if (sAteCnt > 30 || sRulefor60 > 120) throw new Exception("存档回合数据无效");

        List<String> bRows = rows.subList(1, rows.size());
        String suf = digest(turnnow + "\n" + sRulefor60 + "\n" + sAteCnt + "\n" + String.join("\n", bRows));
        if (current && !rows.get(0).endsWith(suf)) {
            throw new Exception("存档内容校验失败，文件可能已损坏");
        }

        //=============
        //Pure Loader
        //=============
        int[][] count = new int[2][7];
        Board b = new Board();
        for (int x = 0; x < Board.ROWS; x++) {
            String l = bRows.get(x);
            if (l.length() != Board.COLS) {
                throw new Exception("存档棋盘格式无效");
            }
            for (int y = 0; y < Board.COLS; y++) {
                char tok = l.charAt(y);
                Piece p = piece(tok);
                b.setPieces(x, y, p);
                if (p != null) {
                    int type = tokType(tok);
                    int turn1 = p.isRed() ? 0 : 1;
                    //count[turn1][type]++;
                    int[] limits = {1, 2, 2, 2, 2, 2, 5};
                    if (++count[turn1][type] > limits[type]) {
                        throw new Exception("存档棋子数量无效");
                    }
                }
            }
        }
        if (count[0][0] != 1 || count[1][0] != 1) {
            throw new Exception("存档缺少将帅或棋子数量异常");
        }
        b.Redturn = turnnow.equals("R");
        GameSave s = new GameSave();
        s.board = b;
        s.rulefor60 = sRulefor60;
        s.ateCnt = sAteCnt;
        return s;
    }


    private static int tokType(char c) {
        c = Character.toUpperCase(c);
        return switch (c) {
            case 'A' -> 0;
            case 'B' -> 1;
            case 'C' -> 2;
            case 'D' -> 3;
            case 'E' -> 4;
            case 'F' -> 5;
            default -> 6;
        };
    }


    private static char code(Piece p) {
        if (p == null) {
            return '.';
        }
        char c = switch (p.getName()) {
            case "将", "帅" -> 'A';
            case "相", "象" -> 'C';
            case "士", "仕" -> 'B';
            case "车" -> 'E';
            case "炮" -> 'F';
            case "马" -> 'D';
            default -> 'P';
        };
        //char c=n.equals("帅")||n.equals("将")?'A':n.equals("仕")||n.equals("士")?'B':n.equals("相")||n.equals("象")?'C':n.equals("马")?'D':n.equals("车")?'E':n.equals("炮")?'F':'P';
        if (p.isRed()) {
            return c;
        } else {
            return Character.toLowerCase(c);
        }
    }


    private static Piece piece(char p) throws Exception {
        if (p == '.') return null;
        boolean red = Character.isUpperCase(p);
        return switch (Character.toUpperCase(p)) {
            case 'A' -> new ShuaiPiece(red);
            case 'B' -> new ShiPiece(red);
            case 'C' -> new XiangPiece(red);
            case 'D' -> new MaPiece(red);
            case 'E' -> new ChePiece(red);
            case 'F' -> new PaoPiece(red);
            case 'P' -> new BingPiece(red);
            default -> throw new Exception("存档棋子无效");
        };
    }
}
