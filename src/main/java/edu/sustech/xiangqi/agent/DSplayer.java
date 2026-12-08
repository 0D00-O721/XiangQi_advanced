package edu.sustech.xiangqi.agent;

import edu.sustech.xiangqi.model.Board;
import edu.sustech.xiangqi.model.Piece;
import edu.sustech.xiangqi.view.ModernUI;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.spec.DSAParameterSpec;
import java.util.List;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.io.IOException;


public class DSplayer {
    private static Board board;
    private static int fromRow = 0;
    private static int fromCol = 0;
    private static int toRow = 0;
    private static int toCol = 0;
    private static Piece DSate = null;
    private static Piece piece = null;
    private static String lastError = "无";
    private static String reply = "";
    private static final String userPath = System.getProperty("user.home");
    private static final Path DSpath = Path.of(userPath + "/XiangQi_advanced/saves/DS_config.txt");

    public DSplayer(Board board) {
        this.board = board;
    }

    public static String getLastError() {
        return lastError;
    }

    public static String getReply() {
        return reply;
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

    public static void setAPIkey(String key) {
        Path dirPath = Path.of(userPath + "/XiangQi_advanced/saves");
        try {
            //如果没有文件夹就先创建
            if (!Files.exists(dirPath)) Files.createDirectories(dirPath);
            //判断配置文件在不在
            if (!Files.exists(DSpath)) {
                List<String> lines = List.of("API_key:", key, "Character", " ");
                Files.write(DSpath, lines);
            } else {
                List<String> DSconfig = Files.readAllLines(DSpath);
                DSconfig.set(1, key);
                Files.write(DSpath, DSconfig);
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public static boolean hasAPIkey() {
        try {
            List<String> DSconfig = Files.readAllLines(DSpath);
            String s = DSconfig.get(1);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private String getAPIkey() {
        try {
            List<String> DSconfig = Files.readAllLines(DSpath);
            return DSconfig.get(1);
        } catch (IOException e) {
            return "void";
        }
    }

    public static void setCharacter(String character) {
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

    public static String getCharacter() {
        String defaultChar = "你是一个象棋AI，负责读取局面、简单思考并输出走法。";
        try {
            if (Files.exists(DSpath)) {
                //存在就读取
                List<String> DSconfig = Files.readAllLines(DSpath);
                if (DSconfig.get(3).trim().isEmpty()) return defaultChar;
                return DSconfig.get(3);
            } else {
                return defaultChar;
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

    private boolean isAPIkeyOK(String resbody) {
        String mod = "{\"error\":{\"message\":\"Authentication Fails, Your api key:";
        for (int i = 0; i < mod.length(); i++) {
            if (resbody.charAt(i) != mod.charAt(i)) return true;
        }
        return false;
    }

    private int getMove(String resbody) {
        //匹配寻找正文内容
        String mod = "\"content\":\"";
        int ans = 0;
        for (int i = 12; i <= 50000; i++) {
            int lth = mod.length();
            boolean isMod = true;
            for (int j = 0; j < lth; j++) {
                if (resbody.charAt(i - j) != mod.charAt(lth - j - 1)) {
                    isMod = false;
                    break;
                }
            }
            if (isMod) {
                //找到了就输出走法、存储评价
                //提取走法
                for (int k = 1; k <= 4; k++) ans = (ans + (resbody.charAt(i + k) - '0')) * 10;
                System.out.println(ans);
                //提取AI评价
                reply = ": ";
                for (int k = 5; resbody.charAt(i + k) != '\"'; k++) {
                    reply += resbody.charAt(i + k);
                }
                System.out.println(reply);
                return ans;
            }
        }
        return -1;
    }

    //info: DSgo函数：让deepseekAI进行思考然后给出走法。
    //      注意：该方法会自动合法移动棋盘，外部只需要读取数据并播放移动动画即可。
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
            String content = "你需要下中国象棋。你是" +
                    character +
                    "\n**你需要依据我给你的棋盘来告诉我下一步怎么走。\n棋盘如下(10行9列)：\n" +
                    showBoard +
                    "\n\n现在你是" +
                    (isRed ? "红方" : "黑方") +
                    "\n你的回答格式：四个数字abcd+一个中文字符串（紧贴着，无空格,有句尾标点）, 四个数字代表把a行b列的棋子移动到c行d列，中文字符串是基于你的人设，在下完这一步的简洁评价（如：吃我一招！/哈哈抓住漏洞了~/），评价不超过15字" +
                    "\n**特别注意：不需要过多思考！简化思考！如果你思考过多，请立即停下并输出你认为还不错的一步及其评价。不要有其它额外输出\n" +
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
                      "model": "deepseek-chat",
                      "messages": [
                        {"role": "user", "content": "%s"}
                      ],
                      "max_tokens": 7500,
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
                //判断API key是否正常
                if (!isAPIkeyOK(resbody)) return -1;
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
                    DSate = board.getPieceAt(tr, tc);
                    piece = board.getPieceAt(fr, fc);

                    int move = board.tryMove(fr, fc, tr, tc);
                    if (move > 0) {
                        warning = "注意：你上次回答相同的问题的时候走出了非法棋子，请检查将军、飞将、移动起点终点是否正常等";
                    } else if (move == -2) {
                        return 2;
                    } else if (move == -3) {
                        return 3;
                    } else {
                        return 0;
                    }
                } else {
                    warning = "注意：你上次回答相同的问题的时候思考过久。现在你只需要简单判断，凭象棋感觉下一步棋便可。";
                }
            } catch (IOException e) {
                warning = "";
            } catch (InterruptedException e) {
                warning = "";
            }
        }
        return -2;
    }
}
