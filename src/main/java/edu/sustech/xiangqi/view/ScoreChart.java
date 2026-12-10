package edu.sustech.xiangqi.view;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseEvent;

public final class ScoreChart extends JScrollPane {
    private static final Color BG = new Color(38, 30, 24);
    private static final Color LN = new Color(112, 78, 46);
    private static final Color REDC = new Color(178, 38, 38);
    private static final Color BLC = new Color(48, 44, 40);
    private static final Color LY = new Color(249, 232, 200);
    private ChartPanel chartPanel;
    private final int d = 20;
    private int h;
    private int w;
    private int cnt;
    private int[] points;
    private int change;


    public ScoreChart() {
        chartPanel = new ChartPanel();
        setViewportView(chartPanel);
        setHorizontalScrollBarPolicy(HORIZONTAL_SCROLLBAR_ALWAYS);
        setVerticalScrollBarPolicy(VERTICAL_SCROLLBAR_NEVER);
        setBackground(LY);
        this.points = new int[11451];
        this.points[0] = 0;
        this.cnt = 0;
        this.w = 260;
        this.change = 10;
    }

    public int getPoints(int idx) {
        return points[idx];
    }

    public void addScore(int score) {
        addScore(score, false);
    }

    public void addScore(int score, boolean isZero) {
        int idx = isZero ? 0 : ++cnt;
        points[idx] = score;
        double paintMax = 0.75 * ((double) h / 2);
        if (Math.abs(score / change) > paintMax) change = (int) (((double) Math.abs(score)) / paintMax);
        if (w - d * idx <= 60) w += d;
        chartPanel.revalidate();
        getViewport().doLayout();
        repaint();
        JScrollBar bar = getHorizontalScrollBar();
        bar.setValue(bar.getMaximum());
    }

    public void clearScore() {
        points[0] = 0;
        cnt = 0;
        w = 260;
        change = 10;
        chartPanel.revalidate();
        getViewport().doLayout();
        repaint();
    }

    private final class ChartPanel extends JPanel {
        ChartPanel() {
            super();
            setBackground(LY);
        }

        private void drawAxis(Graphics2D g2d) {
            for (int i = 0; i * d <= w; i++) {
                g2d.setStroke(new BasicStroke(0.3f));
                g2d.setColor(LN);
                g2d.drawLine(i * d, 0, i * d, h);
            }
        }

        private void drawRBPoint(int idx, Graphics2D g2d) {
            int score = points[idx];
            if (score > 0) g2d.setColor(REDC);
            else if (score < 0) g2d.setColor(BLC);
            else g2d.setColor(BG);
            g2d.setStroke(new BasicStroke(1.5f));
            //画点
            g2d.fillOval(d * idx - 3, (h / 2) - (score / change) - 3, 6, 6);
            //画字
            String nums = Integer.toString(idx);
            int offset = 3 * nums.length();
            g2d.setColor((idx % 2 == 0) ? BLC : REDC);
            g2d.drawString(nums, d * idx - offset, h - 3);
        }

        private void drawRBLine(int p1, int p2, Graphics2D g2d) {
            int s1 = points[p1];
            int s2 = points[p2];
            g2d.setStroke(new BasicStroke(2.0f));
            if (s1 * s2 < 0) {
                int mid = Math.abs((int) (d * ((double) s1 / (s1 - s2))));
                g2d.setColor(s1 > 0 ? REDC : BLC);
                g2d.drawLine(p1 * d, (h / 2) - s1 / change, p1 * d + mid, h / 2);
                g2d.setColor(s2 > 0 ? REDC : BLC);
                g2d.drawLine(p1 * d + mid, h / 2, p2 * d, (h / 2) - s2 / change);
            } else {
                if (s1 == 0 && s2 == 0) g2d.setColor(BG);
                else if (s1 > 0 || s2 > 0) g2d.setColor(REDC);
                else g2d.setColor(BLC);
                g2d.drawLine(p1 * d, (h / 2) - s1 / change, p2 * d, (h / 2) - s2 / change);
            }
        }

        @Override
        public Dimension getPreferredSize() {
            h = getViewport().getHeight();
            return new Dimension(w, h);
        }

        @Override
        public String getToolTipText(MouseEvent e) {
            int mx = e.getX();
            int idx = (int) Math.round((double) mx / 20);
            if (idx > cnt) return "";
            int score = points[idx];
            String adv;
            if (score == 0) adv = "平手";
            else adv = score > 0 ? "红优" : "黑优";
            return String.format("第%d步：%s|%d分", idx, adv, points[idx]);
        }

        @Override
        public void paintComponent(Graphics g) {
            setToolTipText("");//开启鼠标检测
            h = getViewport().getHeight();
            super.paintComponent(g);
            Graphics2D g2d = (Graphics2D) g.create();
            //打开抗锯齿
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            //画中轴线
            g2d.setColor(LN);
            g2d.setStroke(new BasicStroke(1.5f));
            g2d.drawLine(0, h / 2, w, h / 2);
            //画坐标轴
            drawAxis(g2d);
            //画线
            for (int i = 1; i <= cnt; i++) drawRBLine(i - 1, i, g2d);
            //画点
            for (int i = 0; i <= cnt; i++) drawRBPoint(i, g2d);

        }
    }
}
