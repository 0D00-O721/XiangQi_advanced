package edu.sustech.xiangqi.controller;

import edu.sustech.xiangqi.model.Board;
import edu.sustech.xiangqi.model.Piece;
import edu.sustech.xiangqi.AccountStore;
import edu.sustech.xiangqi.view.BoardPanel;
import edu.sustech.xiangqi.view.ModernUI;
import edu.sustech.xiangqi.search.Searcher;
import edu.sustech.xiangqi.agent.DSplayer;
import edu.sustech.xiangqi.agent.CodexAppServer;
import edu.sustech.xiangqi.agent.McpServer;
import edu.sustech.xiangqi.net.LanMatch;

import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Consumer;

// 鼠标点击和悬停
public class ChessController extends MouseAdapter {
    private final Board b;
    private final BoardPanel bp;
    private final Searcher searcher;
    private boolean ai;
    private boolean agentMode;
    private boolean codexMode;
    private boolean thinking;
    private int ateCnt = 0;
    private final DSplayer dsplayer;
    private final CodexAppServer codex;
    //rule60变量：记录多少步没吃子，根据中国象棋规则，120步（60回合）不吃子会直接判和
    private int rule60 = 0;

    private int r0 = -1, c0 = -1;
    private Consumer<String> moveAct;
    private Runnable clearMovesAct;
    private Runnable loadedMovesAct;
    private LanMatch network;
    private boolean localRed;
    private boolean networkClosed;

    public ChessController(Board b, BoardPanel bp, Searcher s) {
        this.b = b;
        this.bp = bp;
        this.searcher = s;
        dsplayer = new DSplayer(b);
        codex = new CodexAppServer(McpServer::setAgentStatus);
    }

    public void setAI(boolean ai) {
        this.ai = ai;
    }

    public void setAgentMode(boolean on) {
        agentMode = on;
    }

    public void setCodexMode(boolean on) { codexMode = on; }

    public String agentMove(int fr, int fc, int tr, int tc) {
        if (!codexMode) return "错误：当前对局未开启 Codex Agent 模式。";
        if (bp.res != 0) return "错误：对局已经结束。";
        if (b.Redturn) return "错误：当前是红方回合，Codex 只能在黑方回合走棋。";
        if (!b.isInside(fr, fc) || !b.isInside(tr, tc)) return "错误：坐标超出棋盘。";
        Piece moved = b.getPieceAt(fr, fc);
        Piece captured = b.getPieceAt(tr, tc);
        int move = b.tryMove(fr, fc, tr, tc);
        if (move > 0) return "错误：走法不合法，Board.tryMove 返回 " + move + "。";
        codex.moveSubmitted();
        recordMove(moved, captured, fr, fc, tr, tc);
        if (captured != null) { rule60 = 0; ateCnt++; }
        else rule60++;
        searcher.output(rule60);
        bp.state();
        bp.moveAnim(b.getPieceAt(tr, tc), captured, fr, fc, tr, tc);
        if (move == -2) { bp.end(2, "绝杀"); return "走棋成功，Codex 将红方绝杀。"; }
        else if (move == -3) { bp.end(2, "困毙"); return "走棋成功，红方被困毙。"; }
        else if (move == -1) return "走棋成功，红方被将军。";
        return "走棋成功。";
    }

    public void setNetworkMatch(LanMatch match) {
        network = match;
        localRed = match.isRed();
    }

    public void startNetwork() {
        if (network != null) network.listen(line -> SwingUtilities.invokeLater(() -> networkMessage(line)), () -> SwingUtilities.invokeLater(this::networkDisconnected));
    }

    public void closeNetwork() {
        networkClosed = true;
        if (network != null) network.close();
    }

    @Override
    public void mouseClicked(MouseEvent e) {
        if (thinking) return;
        if (!SwingUtilities.isLeftMouseButton(e)) return;
        Point p = bp.at(e.getX(), e.getY());
        if (p != null) click(p.y, p.x);
    }

    @Override
    public void mouseMoved(MouseEvent e) {
        if (thinking) return;
        Point p = bp.at(e.getX(), e.getY());
        if (p == null) bp.hv(-1, -1);
        else bp.hv(p.y, p.x);
    }

    @Override
    public void mouseExited(MouseEvent e) {
        if (thinking) return;
        bp.hv(-1, -1);
    }

    private void click(int r, int c) {
        if (bp.res != 0 || thinking || ((ai || agentMode || codexMode) && !b.Redturn) || (network != null && b.Redturn != localRed)) return;//已经下完了，谁也别点

        if (r == r0 && c == c0) {
            clear();
            return;
        }

        Piece cp = b.getPieceAt(r, c);
        if (r0 == -1) {
            // 只能选轮到的一方，而且得有真能走的步
            if (cp != null && cp.isRed() == b.Redturn) {
                if (b.canSel(r, c)) pick(r, c);
                else bp.tip(b.isJiangjun(b.Redturn) ? "这步救不了将" : "这子无处可走");
            }
            return;
        }

        Piece sp = b.getPieceAt(r0, c0);
        if (cp != null && sp != null && cp.isRed() == sp.isRed() && cp.isRed() == b.Redturn) {
            if (b.canSel(r, c)) pick(r, c);
            else bp.tip("这子无处可走");
            return;
        }

        int fr = r0, fc = c0;
        Piece eat = b.getPieceAt(r, c);

        //对应可以走的返回值为-3, -2, -1, 0
        int movetype = b.tryMove(fr, fc, r, c);

        if (movetype <= 0) {
            recordMove(sp, eat, fr, fc, r, c);
            if (network != null) sendNetwork("MOVE|" + fr + "|" + fc + "|" + r + "|" + c);
            clear();
            bp.state();//先算将军，再让动画 fire，免得标签用上一手的 jr
            bp.moveAnim(b.getPieceAt(r, c), eat, fr, fc, r, c);
            if (movetype == -2) bp.end(b.Redturn ? 2 : 1, "绝杀");
            else if (movetype == -3) bp.end(b.Redturn ? 2 : 1, "困毙");

            //更新rule60;
            if (eat != null) {
                rule60 = 0;
                ateCnt++;
            } else rule60++;

            searcher.output(rule60);

            if (ai && bp.res == 0 && !b.Redturn) moveAI();
            else if ((agentMode || codexMode) && bp.res == 0 && !b.Redturn) moveAgent();
        } else {
            //走不了就说清楚为什么
            if (movetype == 7) bp.tip("不能飞将");
            else if (movetype == 8) bp.tip("不能送将");
            else if (movetype == 5) bp.tip("不能吃自己的子");
            else if (movetype == 4) bp.tip("还没轮到你");
            else if (movetype == 6) bp.tip("这一步走不了");
            else if (movetype == 2) clear();
        }
    }

    public void retryAgent() {
        if ((agentMode || codexMode) && !thinking && bp.res == 0 && !b.Redturn) moveAgent();
    }

    public void resignNetwork() {
        if (network == null || bp.res != 0) return;
        if (!sendNetwork("RESIGN")) return;
        bp.end(localRed ? 2 : 1, "认输");
    }

    public void offerDrawNetwork() {
        if (network == null || bp.res != 0) return;
        if (!sendNetwork("DRAW")) return;
        bp.tip("已向对方提出和棋");
    }

    private boolean sendNetwork(String message) {
        try {
            network.send(message);
            return true;
        } catch (Exception e) {
            networkDisconnected();
            return false;
        }
    }

    private void networkMessage(String message) {
        if (network == null || networkClosed || bp.res != 0) return;
        if (message.startsWith("MOVE|")) applyNetworkMove(message);
        else if (message.equals("RESIGN")) bp.end(localRed ? 1 : 2, "对方认输");
        else if (message.equals("DRAW")) {
            boolean accept = ModernUI.confirm(SwingUtilities.getWindowAncestor(bp), "和棋提议", "对方提出和棋，是否接受？");
            boolean sent = sendNetwork(accept ? "DRAW_ACCEPT" : "DRAW_REJECT");
            if (accept && sent) bp.end(3, null);
        } else if (message.equals("DRAW_ACCEPT")) bp.end(3, null);
        else if (message.equals("DRAW_REJECT")) bp.tip("对方拒绝和棋");
        else bp.end(localRed ? 1 : 2, "收到无效的对局数据");
    }

    private void applyNetworkMove(String message) {
        String[] p = message.split("\\|", -1);
        if (p.length != 5 || b.Redturn == localRed) { bp.end(localRed ? 1 : 2, "对方走法数据无效"); return; }
        int fr, fc, tr, tc;
        try {
            fr = Integer.parseInt(p[1]); fc = Integer.parseInt(p[2]);
            tr = Integer.parseInt(p[3]); tc = Integer.parseInt(p[4]);
        } catch (Exception e) {
            bp.end(localRed ? 1 : 2, "对方走法数据无效");
            return;
        }
        if (!b.isInside(fr, fc) || !b.isInside(tr, tc)) { bp.end(localRed ? 1 : 2, "对方走法数据无效"); return; }
        Piece moved = b.getPieceAt(fr, fc);
        Piece captured = b.getPieceAt(tr, tc);
        int move = b.tryMove(fr, fc, tr, tc);
        if (move > 0 || moved == null || moved.isRed() == localRed) { bp.end(localRed ? 1 : 2, "对方走法不合法"); return; }
        recordMove(moved, captured, fr, fc, tr, tc);
        if (captured != null) { rule60 = 0; ateCnt++; }
        else rule60++;
        searcher.output(rule60);
        bp.state();
        bp.moveAnim(b.getPieceAt(tr, tc), captured, fr, fc, tr, tc);
        if (move == -2) bp.end(b.Redturn ? 2 : 1, "绝杀");
        else if (move == -3) bp.end(b.Redturn ? 2 : 1, "困毙");
    }

    private void networkDisconnected() {
        if (networkClosed || network == null || bp.res != 0) return;
        networkClosed = true;
        bp.end(localRed ? 1 : 2, "对方断开连接");
    }

    private void moveAgent() {
        if (codexMode) { moveCodex(); return; }
        moveDeepSeek();
    }

    private void moveCodex() {
        thinking = true;
        bp.tip("Codex Agent 正在读取棋盘并思考…");
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() {
                return codex.playTurn(System.getProperty("user.dir"));
            }

            @Override
            protected void done() {
                thinking = false;
                try {
                    String answer = get();
                    if (answer.startsWith("Agent 请求失败：")) bp.tip(answer);
                } catch (Exception e) {
                    String message = e.getMessage();
                    bp.tip("Codex Agent 请求失败" + (message == null || message.isEmpty() ? "" : "：" + message));
                }
            }
        }.execute();
    }

    private void moveDeepSeek() {
        thinking = true;
        bp.setThinking(true);
        bp.tip("正在请求 DeepSeek…");
        new SwingWorker<Integer, Void>() {
            @Override
            protected Integer doInBackground() {
                return dsplayer.DSgo(false);
            }

            @Override
            protected void done() {
                thinking = false;
                bp.setThinking(false);
                try {
                    int result = get();
                    if (result == -1) {
                        ModernUI.message(bp, "DeepSeek 配置", dsplayer.getLastError(), true);
                        return;
                    }
                    if (result == -2) {
                        ModernUI.message(bp, "DeepSeek 请求失败", dsplayer.getLastError(), true);
                        return;
                    }
                    int fr = dsplayer.getFromRow(), fc = dsplayer.getFromCol();
                    int tr = dsplayer.getToRow(), tc = dsplayer.getToCol();
                    Piece eat = b.getPieceAt(tr, tc);
                    Piece moved = b.getPieceAt(fr, fc);
                    int move = b.tryMove(fr, fc, tr, tc);
                    if (move > 0) {
                        bp.tip("DeepSeek 返回的走法已失效，可重试");
                        return;
                    }
                    recordMove(moved, eat, fr, fc, tr, tc);
                    if (eat != null) {
                        rule60 = 0;
                        ateCnt++;
                    } else rule60++;
                    bp.state();
                    bp.moveAnim(b.getPieceAt(tr, tc), eat, fr, fc, tr, tc);
                    if (move == -2) bp.end(2, "绝杀");
                    else if (move == -3) bp.end(2, "困毙");
                    searcher.output(rule60);
                } catch (Exception e) {
                    ModernUI.message(bp, "DeepSeek 请求失败", dsplayer.getLastError(), true);
                }
            }
        }.execute();
    }

    private void moveAI() {
        thinking = true;
        bp.tip("电脑思考中…");
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                try {
                    Thread.sleep(190);
                } catch (Exception e) {
                }
                bp.setThinking(true);
                try {
                    Thread.sleep(20);
                } catch (Exception e) {
                }
                if (ateCnt >= 16) {
                    Searcher.setMaxDep(Searcher.getMaxDep() + 1);
                    ateCnt = 0;
                }
                searcher.IDA_dfs(false, rule60);
                return null;
            }

            @Override
            protected void done() {
                thinking = false;
                bp.setThinking(false);
                int fr = searcher.getFromRow(), fc = searcher.getFromCol();
                int tr = searcher.getToRow(), tc = searcher.getToCol();
                Piece p = b.getPieceAt(fr, fc);
                Piece AIeat = b.getPieceAt(tr, tc);
                //更新rule60
                if (AIeat != null) {
                    rule60 = 0;
                    ateCnt++;
                } else rule60++;

                if (p == null || p.isRed()) {
                    bp.end(1, "电脑无棋可走");
                    return;
                }
                int move = b.tryMove(fr, fc, tr, tc);
                if (move > 0) {
                    bp.end(1, "电脑无棋可走");
                    return;
                }
                recordMove(p, AIeat, fr, fc, tr, tc);
                bp.state();
                bp.moveAnim(b.getPieceAt(tr, tc), null, fr, fc, tr, tc);
                if (move == -2) bp.end(2, "绝杀");
                else if (move == -3) bp.end(2, "困毙");
                searcher.output(rule60);
            }
        }.execute();
    }

    private void pick(int r, int c) {
        r0 = r;
        c0 = c;
        bp.sel(r, c);
    }

    private void clear() {
        r0 = -1;
        c0 = -1;
        bp.sel(-1, -1);
    }

    public void restart() {
        b.reset();
        r0 = -1;
        c0 = -1;
        thinking = false;
        rule60 = 0;
        ateCnt = 0;
        if (codexMode) codex.newGame();
        bp.resetState();
        if (clearMovesAct != null) clearMovesAct.run();
    }

    public void save(String user) {
        if (user == null) return;
        try {
            AccountStore.save(user, b, rule60, ateCnt);
            ModernUI.message(bp, "存档", "棋局已保存。再次存档会覆盖此账户的旧存档。", false);
        } catch (Exception e) {
            ModernUI.message(bp, "存档失败", e.getMessage(), true);
        }
    }

    public void load(String user) {
        if (user == null || thinking) return;
        try {
            AccountStore.GameSave save = AccountStore.load(user);
            Board saved = save.board;
            for (int r = 0; r < Board.ROWS; r++)
                for (int c = 0; c < Board.COLS; c++) b.setPieces(r, c, saved.getPieceAt(r, c));
            b.Redturn = saved.Redturn;
            r0 = -1;
            c0 = -1;
            rule60 = save.rule60;
            ateCnt = save.ateCnt;
            searcher.output(rule60);
            bp.resetState();
            bp.state();
            bp.repaint();
            if (loadedMovesAct != null) loadedMovesAct.run();
            ModernUI.message(bp, "读档", "棋局已读取。", false);
        } catch (Exception e) {
            ModernUI.message(bp, "读取失败", e.getMessage(), true);
        }
    }

    public void setOnMove(Consumer<String> r) { moveAct = r; }

    public void setOnClearMoves(Runnable r) { clearMovesAct = r; }

    public void setOnLoadedMoves(Runnable r) { loadedMovesAct = r; }

    public void close() { if (codexMode) codex.close(); }

    private void recordMove(Piece moved, Piece captured, int fr, int fc, int tr, int tc) {
        if (moveAct == null || moved == null) return;
        String side = moved.isRed() ? "红方" : "黑方";
        String text = side + "  " + moved.getName() + "  (" + (fr + 1) + "," + (fc + 1) + ") → (" + (tr + 1) + "," + (tc + 1) + ")";
        if (captured != null) text += "  吃" + captured.getName();
        moveAct.accept(text);
    }

}
