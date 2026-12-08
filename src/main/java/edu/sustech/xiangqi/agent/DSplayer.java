package edu.sustech.xiangqi.agent;

import edu.sustech.xiangqi.model.Board;
import edu.sustech.xiangqi.model.Piece;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.ArrayList;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.time.Duration;


public class DSplayer {
    private static Board board;
    private static int fromRow = 0;
    private static int fromCol = 0;
    private static int toRow = 0;
    private static int toCol = 0;
    private static Piece DSate = null;
    private static Piece piece = null;
    private String lastError = "DeepSeek 请求失败，请检查网络和配置。";
    private static final String userPath = System.getProperty("user.home");
    private static final Path DSpath = Path.of(userPath + "/XiangQi_advanced/saves/DS_config.txt");

    public DSplayer(Board board) {
        this.board = board;
    }

    public static Piece getPiece() {
        return piece;
    }

    public static Piece getDSate() {
        return DSate;
    }

    public static int getToCol() {
        return toCol;
    }

    public static int getToRow() {
        return toRow;
    }

    public static int getFromCol() {
        return fromCol;
    }

    public static int getFromRow() {
        return fromRow;
    }

    public void setAPIkey(String key) {
        Path dirPath = Path.of(userPath + "/XiangQi_advanced/saves");
        try {
            //如果没有文件夹就先创建
            if (!Files.exists(dirPath)) Files.createDirectories(dirPath);
            //判断配置文件在不在
            if (!Files.exists(DSpath)) {
                List<String> lines = List.of("API_key:", key, "Character", " ");
                Files.write(DSpath, lines);
            } else {
                List<String> DSconfig = new ArrayList<>(Files.readAllLines(DSpath));
                while (DSconfig.size() < 4) DSconfig.add(" ");
                DSconfig.set(1, key);
                Files.write(DSpath, DSconfig);
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public static boolean hasAPIkey() {
        String key = getAPIkey();
        return !key.equals("void") && !key.trim().isEmpty();
    }

    private static String getAPIkey() {
        try {
            List<String> DSconfig = Files.readAllLines(DSpath);
            return DSconfig.size() > 1 ? DSconfig.get(1) : "void";
        } catch (IOException e) {
            return "void";
        }
    }

    public void setCharacter(String character) {
        try {
            if (Files.exists(DSpath)) {
                //如果存在就提取然后更改
                List<String> DSconfig = Files.readAllLines(DSpath);
                DSconfig.set(3, character);
                Files.write(DSpath, DSconfig);
            } else {
                //如果不存在就创建
                List<String> lines = List.of("API_key:", " ", "Character", character);
                Files.write(DSpath, lines);
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private String getCharacter() {
        try {
            if (Files.exists(DSpath)) {
                //存在就读取
                List<String> DSconfig = Files.readAllLines(DSpath);
                return DSconfig.get(3);
            } else {
                return "你是一个象棋AI，负责读取局面、简单思考并输出走法。";
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private String getBoard() {
        StringBuilder showBoard = new StringBuilder();
        for (int i = 0; i <= 9; i++) {
            showBoard.append(String.format("第%d行：", i + 1));
            for (int j = 0; j <= 8; j++) {
                Piece piece = board.getPieceAt(i, j);
                if (piece == null) showBoard.append("null");
                else showBoard.append(piece.isRed() ? "红" : "黑").append(piece.getName());
                showBoard.append(" ");
            }
            if (i == 4) showBoard.append("\n   楚 河  汉 界\n");
            showBoard.append("\n");
        }
        return showBoard.toString();
    }

    public String getLastError() {
        return lastError;
    }

    private String getMove(String resbody) {
        Matcher m = Pattern.compile("\\\"content\\\"\\s*:\\s*\\\"((?:\\\\.|[^\\\"\\\\])*)\\\"").matcher(resbody);
        if (!m.find()) return null;
        String content = m.group(1).replace("\\n", "\n").replace("\\r", "\r").replace("\\t", "\t").replace("\\\"", "\"").replace("\\\\", "\\").trim();
        if (!content.matches("[0-9]{4}")) return null;
        return content;
    }

    //info: DSgo函数：让deepseekAI进行思考然后给出走法。
    //      返回合法坐标，原棋盘由调用者提交移动。
    //      会根据是否移动返回int值：
    //      -2:三次请求均异常; -1:未设置APIkey; 0:正常行动; 2:DS把人绝杀; 3:DS把人困毙

    public int DSgo(boolean isRed) {
        URI uri = URI.create("https://api.deepseek.com/chat/completions");
        String APIkey = getAPIkey().trim();
        if (APIkey.startsWith("Bearer ")) APIkey = APIkey.substring(7).trim();
        if (APIkey.equals("void") || APIkey.isEmpty()) { lastError = "未找到 DeepSeek API Key，请检查本机配置文件第二行。"; return -1; }
        String showBoard = getBoard();
        String character = getCharacter();
        String warning = "";
        lastError = "DeepSeek 连续返回了无效走法。";
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(12)).build();

        //循环发送请求以应对失败问题，最多发送3次.
        for (int k = 1; k <= 3; k++) {
            String content = "现在你是" +
                    character +
                    "\n**你需要依据我给你的棋盘来告诉我下一步怎么走。\n棋盘如下(10行9列)：\n" +
                    showBoard +
                    "\n\n现在你是" +
                    (isRed ? "红方" : "黑方") +
                    "\n你必须只回答四个数字abcd。坐标从0开始：a和c是行号0到9，b和d是列号0到8，表示从(a,b)走到(c,d)。不要使用1到10的行号，不要输出说明、标点或代码块。\n" +
                    warning;
            //转化为兼容提示词
            String safeContext = content.replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("\r", "\\n")
                    .replace("\n", "\\n")
                    .replace("\r\n", "\\n")
                    .replace("\t", "\\t");
            //创建请求正文
            String bodyJson = String.format("""
                    {
                      "model": "deepseek-flash",
                      "messages": [
                        {"role": "user", "content": "%s"}
                      ],
                      "max_tokens": 64,
                      "thinking": {"type": "disabled"},
                      "temperature": 0.1
                    }
                    """, safeContext);

            System.out.printf("发送请求中(%d)……\n", k);

            //创建完整请求
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(uri)
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + APIkey)
                    .timeout(Duration.ofSeconds(45))
                    .POST(HttpRequest.BodyPublishers.ofString(bodyJson))
                    .build();
            //发送请求
            //接收回复
            try {
                HttpResponse<String> DSresponse = client.send(request, HttpResponse.BodyHandlers.ofString());
                String resbody = DSresponse.body();
                if (DSresponse.statusCode() < 200 || DSresponse.statusCode() >= 300) {
                    String detail = apiMessage(resbody);
                    lastError = "DeepSeek HTTP " + DSresponse.statusCode() + (detail.isEmpty() ? "" : "：" + detail);
                    warning = lastError;
                    if (DSresponse.statusCode() == 401 || DSresponse.statusCode() == 402 || DSresponse.statusCode() == 404 || DSresponse.statusCode() == 422) return -2;
                    continue;
                }
                //提取走法
                String DSmove = getMove(resbody);
                //判断是否是合法答案
                if (DSmove != null) {
                    int fr = DSmove.charAt(0) - '0';
                    int fc = DSmove.charAt(1) - '0';
                    int tr = DSmove.charAt(2) - '0';
                    int tc = DSmove.charAt(3) - '0';

                    //保存为类变量以便外部调用
                    fromRow = fr;
                    toRow = tr;
                    fromCol = fc;
                    toCol = tc;
                    if (!board.isInside(fr, fc) || !board.isInside(tr, tc)) {
                        warning = "坐标必须是0起始的行号0到9、列号0到8。";
                        lastError = "DeepSeek 返回的坐标超出棋盘。";
                        continue;
                    }
                    Piece selected = board.getPieceAt(fr, fc);
                    Piece captured = board.getPieceAt(tr, tc);
                    int move = board.copy().tryMove(fr, fc, tr, tc);
                    if (move > 0) {
                        warning = "上一步走法不合法，请重新选择一着符合中国象棋规则的走法。";
                        lastError = "DeepSeek 返回了不符合象棋规则的走法。";
                    } else {
                        fromRow = fr;
                        toRow = tr;
                        fromCol = fc;
                        toCol = tc;
                        DSate = captured;
                        piece = selected;
                        if (move == -2) return 2;
                        if (move == -3) return 3;
                        return 0;
                    }
                } else {
                    warning = "只输出四位数字，不要带说明、标点或代码块。";
                    lastError = "DeepSeek 回复格式无效，要求模型只返回四位坐标数字。";
                }
            } catch (IOException e) {
                lastError = "连接 DeepSeek 失败：" + shortError(e.getMessage());
                warning = "上次网络请求失败，请重新尝试。";
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                lastError = "DeepSeek 请求已取消。";
                return -2;
            }
        }
        return -2;
    }

    private String apiMessage(String body) {
        Matcher m = Pattern.compile("\\\"message\\\"\\s*:\\s*\\\"((?:\\\\.|[^\\\"\\\\])*)\\\"").matcher(body);
        if (!m.find()) return "请检查 API Key、账户额度和模型权限。";
        return shortError(m.group(1).replace("\\\"", "\"").replace("\\\\", "\\"));
    }

    private String shortError(String s) {
        if (s == null || s.isBlank()) return "网络异常或服务暂不可用。";
        s = s.replace("\r", " ").replace("\n", " ").trim();
        return s.length() > 180 ? s.substring(0, 180) : s;
    }
}
