package dfa;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.geom.QuadCurve2D;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.JPanel;
import javax.swing.UIManager;


public class DfaGraphPanel extends JPanel {

    private static final int NODE_RADIUS = 24;

    private DfaModel model = new DfaModel();
    private String highlightedState;
    private Boolean acceptedHighlight;

    public DfaGraphPanel() {
        setPreferredSize(new Dimension(420, 260));
    }

    public void updateGraph(DfaModel model, String highlightedState, Boolean acceptedHighlight) {
        this.model = model;
        this.highlightedState = highlightedState;
        this.acceptedHighlight = acceptedHighlight;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        List<String> states = new ArrayList<>(model.getStates());
        Color fg = UIManager.getColor("Label.foreground");
        if (fg == null) {
            fg = Color.LIGHT_GRAY;
        }

        if (states.isEmpty()) {
            g2.setColor(new Color(fg.getRed(), fg.getGreen(), fg.getBlue(), 130));
            g2.setFont(getFont().deriveFont(Font.ITALIC, 13f));
            String hint = "Add transitions or load an example to view the state diagram";
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(hint, (getWidth() - fm.stringWidth(hint)) / 2, getHeight() / 2);
            g2.dispose();
            return;
        }

        int cx = getWidth() / 2;
        int cy = getHeight() / 2;
        int layoutRadius = Math.max(55, Math.min(getWidth(), getHeight()) / 2 - 58);

        Map<String, Point> positions = new LinkedHashMap<>();
        if (states.size() == 1) {
            positions.put(states.get(0), new Point(cx, cy));
        } else {
            for (int i = 0; i < states.size(); i++) {
                double angle = Math.PI + (2.0 * Math.PI * i) / states.size();
                int x = cx + (int) Math.round(layoutRadius * Math.cos(angle));
                int y = cy + (int) Math.round(layoutRadius * Math.sin(angle));
                positions.put(states.get(i), new Point(x, y));
            }
        }

        // Group parallel transitions (same from -> to) so labels show as "a, b"
        Map<String, List<String>> groupedEdges = new LinkedHashMap<>();
        for (DfaModel.Transition t : model.getTransitions()) {
            if (!positions.containsKey(t.state()) || !positions.containsKey(t.nextState())) {
                continue;
            }
            String key = t.state() + "\0" + t.nextState();
            groupedEdges.computeIfAbsent(key, k -> new ArrayList<>()).add(t.symbol());
        }

        Color edgeColor = new Color(fg.getRed(), fg.getGreen(), fg.getBlue(), 185);
        g2.setStroke(new BasicStroke(1.6f));
        g2.setFont(getFont().deriveFont(Font.BOLD, 12f));

        // Draw edges
        for (Map.Entry<String, List<String>> entry : groupedEdges.entrySet()) {
            String[] parts = entry.getKey().split("\0", 2);
            String from = parts[0];
            String to = parts[1];
            String label = String.join(", ", entry.getValue());
            Point p1 = positions.get(from);
            Point p2 = positions.get(to);

            g2.setColor(edgeColor);
            if (from.equals(to)) {
                drawSelfLoop(g2, p1, cx, cy, label, fg);
            } else {
                boolean hasReverse = groupedEdges.containsKey(to + "\0" + from);
                drawDirectedEdge(g2, p1, p2, label, hasReverse, fg);
            }
        }

        // Draw start arrow
        Point initPt = positions.get(model.getInitialState());
        if (initPt != null) {
            g2.setColor(new Color(0x4EA1FF));
            g2.setStroke(new BasicStroke(2.0f));
            int sx = initPt.x - NODE_RADIUS - 32;
            int ex = initPt.x - NODE_RADIUS - 3;
            g2.drawLine(sx, initPt.y, ex, initPt.y);
            drawArrowHead(g2, sx, initPt.y, ex, initPt.y);
        }

        // Draw state nodes
        Set<String> finals = model.getFinalStates();
        Color nodeBg = UIManager.getColor("Panel.background");
        if (nodeBg == null) {
            nodeBg = Color.DARK_GRAY;
        }

        for (Map.Entry<String, Point> entry : positions.entrySet()) {
            String state = entry.getKey();
            Point p = entry.getValue();

            Color fill = nodeBg;
            Color border = fg;
            if (state.equals(highlightedState) && acceptedHighlight != null) {
                Color accent = acceptedHighlight ? new Color(0x2EA043) : new Color(0xF85149);
                fill = new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 55);
                border = accent;
            }

            g2.setColor(fill);
            g2.fillOval(p.x - NODE_RADIUS, p.y - NODE_RADIUS, NODE_RADIUS * 2, NODE_RADIUS * 2);

            g2.setColor(border);
            g2.setStroke(new BasicStroke(2.0f));
            g2.drawOval(p.x - NODE_RADIUS, p.y - NODE_RADIUS, NODE_RADIUS * 2, NODE_RADIUS * 2);

            if (finals.contains(state)) {
                int inner = NODE_RADIUS - 5;
                g2.setStroke(new BasicStroke(1.5f));
                g2.drawOval(p.x - inner, p.y - inner, inner * 2, inner * 2);
            }

            g2.setColor(fg);
            g2.setFont(getFont().deriveFont(Font.BOLD, 13f));
            FontMetrics fm = g2.getFontMetrics();
            int tw = fm.stringWidth(state);
            int th = fm.getAscent();
            g2.drawString(state, p.x - tw / 2, p.y + th / 2 - 2);
        }

        g2.dispose();
    }

    private void drawDirectedEdge(Graphics2D g2, Point p1, Point p2, String label, boolean curve, Color labelColor) {
        double dx = p2.x - p1.x;
        double dy = p2.y - p1.y;
        double dist = Math.hypot(dx, dy);
        if (dist < 1) {
            return;
        }

        double ux = dx / dist;
        double uy = dy / dist;

        if (!curve) {
            double sx = p1.x + ux * NODE_RADIUS;
            double sy = p1.y + uy * NODE_RADIUS;
            double ex = p2.x - ux * (NODE_RADIUS + 2);
            double ey = p2.y - uy * (NODE_RADIUS + 2);
            g2.drawLine((int) sx, (int) sy, (int) ex, (int) ey);
            drawArrowHead(g2, sx, sy, ex, ey);

            int mx = (int) ((sx + ex) / 2 - uy * 12);
            int my = (int) ((sy + ey) / 2 + ux * 12);
            drawLabel(g2, label, mx, my, labelColor);
        } else {
            // Offset perpendicular to edge so bidirectional arrows don't overlap
            double nx = -uy;
            double ny = ux;
            double bend = 26;
            double ctrlX = (p1.x + p2.x) / 2.0 + nx * bend;
            double ctrlY = (p1.y + p2.y) / 2.0 + ny * bend;

            double sdx = ctrlX - p1.x;
            double sdy = ctrlY - p1.y;
            double sLen = Math.hypot(sdx, sdy);
            double sx = p1.x + (sdx / sLen) * NODE_RADIUS;
            double sy = p1.y + (sdy / sLen) * NODE_RADIUS;

            double edx = p2.x - ctrlX;
            double edy = p2.y - ctrlY;
            double eLen = Math.hypot(edx, edy);
            double ex = p2.x - (edx / eLen) * (NODE_RADIUS + 2);
            double ey = p2.y - (edy / eLen) * (NODE_RADIUS + 2);

            g2.draw(new QuadCurve2D.Double(sx, sy, ctrlX, ctrlY, ex, ey));
            drawArrowHead(g2, ctrlX, ctrlY, ex, ey);

            int lx = (int) (0.25 * sx + 0.5 * ctrlX + 0.25 * ex + nx * 8);
            int ly = (int) (0.25 * sy + 0.5 * ctrlY + 0.25 * ey + ny * 8);
            drawLabel(g2, label, lx, ly, labelColor);
        }
    }

    private void drawSelfLoop(Graphics2D g2, Point p, int cx, int cy, String label, Color labelColor) {
        double dx = p.x - cx;
        double dy = p.y - cy;
        double len = Math.hypot(dx, dy);
        double ux = len < 1 ? 0 : dx / len;
        double uy = len < 1 ? -1 : dy / len;

        int loopR = 16;
        int lx = p.x + (int) Math.round(ux * (NODE_RADIUS + loopR - 4));
        int ly = p.y + (int) Math.round(uy * (NODE_RADIUS + loopR - 4));
        g2.drawOval(lx - loopR, ly - loopR, loopR * 2, loopR * 2);

        int tx = p.x + (int) Math.round(ux * (NODE_RADIUS + loopR * 2 + 8));
        int ty = p.y + (int) Math.round(uy * (NODE_RADIUS + loopR * 2 + 8));
        drawLabel(g2, label, tx, ty, labelColor);
    }

    private void drawArrowHead(Graphics2D g2, double x1, double y1, double x2, double y2) {
        double angle = Math.atan2(y2 - y1, x2 - x1);
        int size = 8;
        int ax1 = (int) Math.round(x2 - size * Math.cos(angle - Math.PI / 6));
        int ay1 = (int) Math.round(y2 - size * Math.sin(angle - Math.PI / 6));
        int ax2 = (int) Math.round(x2 - size * Math.cos(angle + Math.PI / 6));
        int ay2 = (int) Math.round(y2 - size * Math.sin(angle + Math.PI / 6));
        g2.drawLine((int) x2, (int) y2, ax1, ay1);
        g2.drawLine((int) x2, (int) y2, ax2, ay2);
    }

    private void drawLabel(Graphics2D g2, String label, int x, int y, Color color) {
        g2.setColor(color);
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(label, x - fm.stringWidth(label) / 2, y + fm.getAscent() / 2 - 2);
    }
}
