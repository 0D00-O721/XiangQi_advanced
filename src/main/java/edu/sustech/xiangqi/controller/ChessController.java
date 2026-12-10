package edu.sustech.xiangqi.controller;

import edu.sustech.xiangqi.model.Board;
import edu.sustech.xiangqi.model.Piece;
import edu.sustech.xiangqi.AccountStore;
import edu.sustech.xiangqi.view.BoardPanel;
import edu.sustech.xiangqi.view.ChessFrame;
import edu.sustech.xiangqi.view.ModernUI;
import edu.sustech.xiangqi.search.Searcher;
import edu.sustech.xiangqi.agent.DSplayer;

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
    private final ChessFrame chessFrame;
    private boolean ai;
    private boolean agentMode;
    private boolean thinking;
    private int ateCnt = 0;
    private int turns = 0;
    private final DSplayer dsplayer;
    //rule60变量：记录多少步没吃子，根据中国象棋规则，120步（60回合）不吃子会直接判和
    private int rule60 = 0;

    private int r0 = -1, c0 = -1;
    private Consumer<String> moveAct;
    private Runnable clearMovesAct;
    private Runnable loadedMovesAct;

    public ChessController(Board b, BoardPanel bp, Searcher s, ChessFrame chessFrame) {
        this.b = b;
        this.bp = bp;
        this.searcher = s;
        this.chessFrame = chessFrame;
        dsplayer = new DSplayer(b);
    }

    public void setAI(boolean ai) {
        this.ai = ai;
    }

    public void setAgentMode(boolean on) {
        agentMode = on;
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
        if (bp.res != 0 || thinking || ((ai || agentMode) && !b.Redturn)) return;//已经下完了，谁也别点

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
            turns++;
            recordMove(sp, eat, fr, fc, r, c);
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
            //判断和棋、如果没自动和棋就继续进行游戏
            checkDraw();
            searcher.output(rule60);

            if (ai && bp.res == 0 && !b.Redturn) moveAI();
            else if (agentMode && bp.res == 0 && !b.Redturn) moveAgent();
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

    //检查是否满足自动和棋条件
    private void checkDraw() {
        if (bp.res != 0) return;
        if (rule60 >= 118) bp.end(3, "连续60回合未吃子，本局和棋");
        else if (!b.hasAttack()) bp.end(3, "双方均无进攻子力，本局和棋");
    }

    public void retryAgent() {
        if (agentMode && !thinking && bp.res == 0 && !b.Redturn) moveAgent();
    }

    private void moveAgent() {
        thinking = true;
        bp.tip("正在请求 DeepSeek…");
        new SwingWorker<Void, Void>() {
            int dsmove = 0;

            @Override
            protected Void doInBackground() {
                try {
                    Thread.sleep(190);
                } catch (Exception e) {
                }
                bp.setThinking(true);
                ChessFrame.modifyReply("*思考中……", true);
                try {
                    Thread.sleep(20);
                } catch (Exception e) {
                }
                dsmove = dsplayer.DSgo(false);
                return null;
            }

            @Override
            protected void done() {
                thinking = false;
                bp.setThinking(false);
                try {
                    if (dsmove == -1) {
                        ModernUI.message(bp, "DeepSeek 配置", "APIkey异常，请重新设置APIkey后再请求", true);
                        return;
                    }
                    if (dsmove == -2) {
                        ModernUI.message(bp, "DeepSeek 请求失败", "请求超时，请重新请求", true);
                        return;
                    }
                    turns++;
                    ChessFrame.modifyReply(DSplayer.getReply(), false);
                    int fr = DSplayer.getFromRow(), fc = DSplayer.getFromCol();
                    int tr = DSplayer.getToRow(), tc = DSplayer.getToCol();
                    Piece eat = DSplayer.getDSate();
                    recordMove(DSplayer.getPiece(), eat, fr, fc, tr, tc);
                    if (eat != null) {
                        rule60 = 0;
                        ateCnt++;
                    } else rule60++;
                    bp.state();
                    bp.moveAnim(DSplayer.getPiece(), eat, fr, fc, tr, tc);
                    if (dsmove == 2) bp.end(2, "绝杀");
                    else if (dsmove == 3) bp.end(2, "困毙");
                    checkDraw();
                    searcher.output(rule60);
                } catch (Exception e) {
                    ModernUI.message(bp, "DeepSeek 请求失败", "出错了，请尝试重新请求", true);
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
                turns++;
                recordMove(p, AIeat, fr, fc, tr, tc);
                bp.state();
                bp.moveAnim(b.getPieceAt(tr, tc), null, fr, fc, tr, tc);
                if (move == -2) bp.end(2, "绝杀");
                else if (move == -3) bp.end(2, "困毙");
                checkDraw();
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
        if (thinking) return;
        searcher.clearScoreChart();
        b.reset();
        r0 = -1;
        c0 = -1;
        thinking = false;
        rule60 = 0;
        ateCnt = 0;
        turns = 0;
        bp.resetState();
        if (clearMovesAct != null) clearMovesAct.run();
    }

    public void save(String user) {
        if (user == null || thinking || bp.res != 0) return;
        try {
            AccountStore.save(user, b, rule60, ateCnt, turns, chessFrame.getRecordS());
            ModernUI.message(bp, "存档", "棋局已保存，再次存档会覆盖此账户的旧存档。", false);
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
            searcher.clearScoreChart();
            turns = save.turns;
            if (loadedMovesAct != null) loadedMovesAct.run();
            chessFrame.setSavedList(save);
            b.Redturn = saved.Redturn;
            r0 = -1;
            c0 = -1;
            rule60 = save.rulefor60;
            ateCnt = save.ateCnt;
            bp.resetState();
            bp.state();
            bp.repaint();
            ModernUI.message(bp, "读档", "棋局已读取。", false);
            if (ai && !b.Redturn && bp.res == 0) moveAI();
            else if (agentMode && !b.Redturn && bp.res == 0) moveAgent();
        } catch (Exception e) {
            ModernUI.message(bp, "读取失败", e.getMessage(), true);
        }
    }

    public void setOnMove(Consumer<String> r) {
        moveAct = r;
    }

    public void setOnClearMoves(Runnable r) {
        clearMovesAct = r;
    }

    public void setOnLoadedMoves(Runnable r) {
        loadedMovesAct = r;
    }

    private void recordMove(Piece moved, Piece captured, int fr, int fc, int tr, int tc) {
        if (moveAct == null || moved == null) return;
        String side = moved.isRed() ? "红方" : "黑方";
        String text = side + "  " + moved.getName() + "  (" + (fr + 1) + "," + (fc + 1) + ") → (" + (tr + 1) + "," + (tc + 1) + ")";
        if (captured != null) text += "  吃" + captured.getName();
        StringBuilder step = new StringBuilder();
        step.append(AccountStore.code(moved));
        step.append(AccountStore.code(captured));
        step.append(fr).append(fc).append(tr).append(tc);
        chessFrame.setMoveStep(turns, step.toString());
        moveAct.accept(text);
    }

}
