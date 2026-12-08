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


public class DSplayer {
    private static Board board;
    private static int fromRow = 0;
    private static int fromCol = 0;
    private static int toRow = 0;
    private static int toCol = 0;
    private static Piece DSate = null;
    private static Piece piece = null;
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

    private int getMove(String resbody) {
        Matcher m = Pattern.compile("\\\"content\\\"\\s*:\\s*\\\"((?:\\\\.|[^\\\"\\\\])*)\\\"").matcher(resbody);
        if (!m.find()) return -1;
        String content = m.group(1).replace("\\n", "\n").replace("\\r", "\r").replace("\\t", "\t").replace("\\\"", "\"").replace("\\\\", "\\").trim();
        if (!content.matches("[0-9]{4}")) return -1;
        return Integer.parseInt(content);
    }

    //info: DSgo函数：让deepseekAI进行思考然后给出走法。
    //      返回合法坐标，原棋盘由调用者提交移动。
    //      会根据是否移动返回int值：
    //      -2:三次请求均异常; -1:未设置APIkey; 0:正常行动; 2:DS把人绝杀; 3:DS把人困毙

    public int DSgo(boolean isRed) {
        URI uri = URI.create("https://api.deepseek.com/chat/completions");
        String APIkey = getAPIkey();
        if (APIkey.equals("void")) return -1;
        String showBoard = getBoard();
        String character = getCharacter();
        String warning = "";

        //循环发送请求以应对失败问题，最多发送3次.
        for (int k = 1; k <= 3; k++) {
            String content = "现在你是" +
                    character +
                    "\n**你需要依据我给你的棋盘来告诉我下一步怎么走。\n棋盘如下(10行9列)：\n" +
                    showBoard +
                    "\n\n现在你是" +
                    (isRed ? "红方" : "黑方") +
                    "\n你只能回答四个数字abcd,代表把a行b列的棋子移动到c行d列。\n**特别注意：不需要过多思考！简化思考！如果你思考过多，请立即停下并输出你认为还不错的一步。不要有其它额外输出\n" +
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
                      "max_tokens": 5000,
                      "reasoning_effort": "low"
                    }
                    """, safeContext);

            System.out.printf("发送请求中(%d)……\n", k);

            //创建完整请求
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(uri)
                    .header("Content-Type", "application/json")
                    .header("Authorization", String.format("Bearer %s", getAPIkey()))
                    .POST(HttpRequest.BodyPublishers.ofString(bodyJson))
                    .build();
            //发送请求
            HttpClient client = HttpClient.newHttpClient();

            //接收回复
            try {
                HttpResponse<String> DSresponse = client.send(request, HttpResponse.BodyHandlers.ofString());
                String resbody = DSresponse.body();
                System.out.printf("服务器返回的内容(%d): %s\n", k, resbody);
                if (DSresponse.statusCode() < 200 || DSresponse.statusCode() >= 300) {
                    warning = "DeepSeek API 返回 HTTP " + DSresponse.statusCode() + "，请检查 API Key 和额度。";
                    continue;
                }
                //提取走法
                int DSmove = getMove(resbody);
                //判断是否是合法答案
                if (DSmove > 0 && DSmove / 100000 == 0) {
                    DSmove /= 10;
                    int tc = DSmove % 10 - 1;
                    DSmove /= 10;
                    int tr = DSmove % 10 - 1;
                    DSmove /= 10;
                    int fc = DSmove % 10 - 1;
                    DSmove /= 10;
                    int fr = DSmove % 10 - 1;

                    //保存为类变量以便外部调用
                    fromRow = fr;
                    toRow = tr;
                    fromCol = fc;
                    toCol = tc;
                    if (!board.isInside(fr, fc) || !board.isInside(tr, tc)) {
                        warning = "返回坐标超出棋盘范围，请只回答有效坐标。";
                        continue;
                    }
                    Piece selected = board.getPieceAt(fr, fc);
                    Piece captured = board.getPieceAt(tr, tc);
                    int move = board.copy().tryMove(fr, fc, tr, tc);
                    if (move > 0) {
                        warning = "注意：你上次回答相同的问题的时候走出了非法棋子，请检查将军、飞将、移动起点终点是否正常等";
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
                    warning = "注意：你上次回答相同的问题的时候思考过久。现在你只需要简单判断，凭象棋感觉下一步棋便可。";
                }
            } catch (IOException e) {
                warning = "";
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return -2;
            }
        }
        return -2;
    }
}
