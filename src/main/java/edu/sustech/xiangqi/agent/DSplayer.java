package edu.sustech.xiangqi.agent;

import edu.sustech.xiangqi.model.Board;
import edu.sustech.xiangqi.model.Piece;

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
    private static String walk = "void";
    private static final String userPath = System.getProperty("user.home");
    private static final Path DSpath = Path.of(userPath + "/XiangQi_advanced/saves/DS_config.txt");

    public DSplayer(Board board) {
        this.board = board;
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
                List<String> DSconfig = Files.readAllLines(DSpath);
                DSconfig.set(1, key);
                Files.write(DSpath, DSconfig);
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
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

    public int DSgo(boolean isRed) {
        URI uri = URI.create("https://api.deepseek.com/chat/completions");
        String APIkey = getAPIkey();
        if (APIkey.equals("void")) return -1;
        String showBoard = getBoard();
        String character = getCharacter();
        String content = "现在你是" +
                character +
                "\n**你需要依据我给你的棋盘来告诉我下一步怎么走。\n棋盘如下(10行9列)：\n" +
                showBoard +
                "\n\n现在你是" +
                (isRed ? "红方" : "黑方") +
                "\n你只能回答四个数字abcd,代表把a行b列的棋子移动到c行d列。\n**特别注意：不需要过多思考！确保你的思考不超过2000token！时刻注意！如果你思考过多，请立即停下并输出你认为还不错的一步。不要有其它额外输出";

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
                  "max_tokens": 3000,
                  "reasoning_effort": "low"
                }
                """, safeContext);

        System.out.printf("发送请求中……\n");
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
            System.out.println("服务器返回的内容: " + resbody);
            //匹配寻找正文内容
            String mod = "\"content\":\"";
            for (int i = 12; i > 0; i++) {
                int lth = mod.length();
                boolean isMod = true;
                for (int j = 0; j < lth; j++) {
                    if (resbody.charAt(i - j) != mod.charAt(lth - j - 1)) {
                        isMod = false;
                        break;
                    }
                }
                if (isMod) {
                    int ans = 0;
                    for (int k = 1; k <= 4; k++) ans = (ans + (resbody.charAt(i + k) - '0')) * 10;
                    return ans;
                }
            }
        } catch (IOException e) {
            return 0;
        } catch (InterruptedException e) {
            return 0;
        }
        return 0;
    }
}
