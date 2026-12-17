package view;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/** Zone de discussion avec bulles (messages reçus à gauche, vos messages à droite). */
public class ChatView extends JComponent implements Scrollable {

    private enum Kind { MINE, OTHER, SYSTEM }

    private static class Entry {
        Kind kind;
        boolean priv;          // message privé
        String header;         // ligne du haut de la bulle (auteur ou "Privé · ..."), peut être null
        String sender, time, text;
        List<String> lines = new ArrayList<>();
        int y, bubbleW, bubbleH;
    }

    private static final int MARGIN = 18, GAP = 10, PAD_X = 14, PAD_Y = 9, MAX_ENTRIES = 500;

    // Couleurs des messages privés (ambre sur fond sombre)
    private static final Color PRIV_BG     = new Color(0x3A2A0B);
    private static final Color PRIV_BORDER = new Color(0xF59E0B);
    private static final Color PRIV_HEADER = new Color(0xFBBF24);

    private final Font bodyFont  = Theme.font(Font.PLAIN, 14);
    private final Font smallFont = Theme.font(Font.PLAIN, 11);
    private final Font nameFont  = Theme.font(Font.BOLD, 12);

    private final List<Entry> entries = new ArrayList<>();
    private int layoutWidth = -1;
    private int totalHeight = 0;

    public ChatView() {
        addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) {
                if (getWidth() != layoutWidth) {
                    layoutAll(getWidth());
                    revalidate();
                    repaint();
                }
            }
        });
    }

    // ---------- API ----------
    public void addMessage(String sender, String time, String text, boolean mine) {
        Entry e = new Entry();
        e.kind = mine ? Kind.MINE : Kind.OTHER;
        e.sender = sender;
        e.header = mine ? null : sender;
        e.time = time;
        e.text = text;
        add(e, mine);
    }

    /** Message privé : "other" est l'autre personne de la conversation. */
    public void addPrivate(String other, String time, String text, boolean mine) {
        Entry e = new Entry();
        e.kind = mine ? Kind.MINE : Kind.OTHER;
        e.priv = true;
        e.sender = other;
        e.header = mine ? "Privé · à " + other : "Privé · de " + other;
        e.time = time;
        e.text = text;
        add(e, true);
    }

    public void addSystem(String text) {
        Entry e = new Entry();
        e.kind = Kind.SYSTEM;
        e.text = text;
        add(e, false);
    }

    public void clear() {
        entries.clear();
        layoutAll(Math.max(layoutWidth, 1));
        revalidate();
        repaint();
    }

    private void add(Entry e, boolean forceScroll) {
        boolean stick = forceScroll || isNearBottom();
        entries.add(e);
        if (entries.size() > MAX_ENTRIES) entries.remove(0);
        if (layoutWidth > 0) layoutAll(layoutWidth);
        revalidate();
        repaint();
        if (stick) SwingUtilities.invokeLater(this::scrollToBottom);
    }

    private JScrollBar scrollBar() {
        JScrollPane sp = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, this);
        return sp == null ? null : sp.getVerticalScrollBar();
    }

    private boolean isNearBottom() {
        JScrollBar sb = scrollBar();
        return sb == null || sb.getValue() + sb.getVisibleAmount() >= sb.getMaximum() - 60;
    }

    private void scrollToBottom() {
        JScrollBar sb = scrollBar();
        if (sb != null) sb.setValue(sb.getMaximum());
    }

    // ---------- mise en page ----------
    private void layoutAll(int width) {
        layoutWidth = width;
        if (width <= 0) return;
        FontMetrics body = getFontMetrics(bodyFont);
        FontMetrics small = getFontMetrics(smallFont);
        FontMetrics name = getFontMetrics(nameFont);
        int maxBubble = Math.max(200, (int) (width * 0.68));
        int y = MARGIN;

        for (Entry e : entries) {
            if (e.kind == Kind.SYSTEM) {
                e.lines = wrap(e.text, small, Math.max(100, width - 2 * MARGIN - 40));
                int w = 0;
                for (String l : e.lines) w = Math.max(w, small.stringWidth(l));
                e.bubbleW = w + 28;
                e.bubbleH = e.lines.size() * small.getHeight() + 10;
            } else {
                e.lines = wrap(e.text, body, maxBubble - 2 * PAD_X);
                int textW = 0;
                for (String l : e.lines) textW = Math.max(textW, body.stringWidth(l));
                if (e.header != null) textW = Math.max(textW, name.stringWidth(e.header));
                textW = Math.max(textW, small.stringWidth(e.time));
                e.bubbleW = textW + 2 * PAD_X;
                e.bubbleH = 2 * PAD_Y + (e.header != null ? name.getHeight() + 2 : 0)
                          + e.lines.size() * body.getHeight() + 2 + small.getHeight();
            }
            e.y = y;
            y += e.bubbleH + GAP;
        }
        totalHeight = y + MARGIN - GAP;
    }

    private static List<String> wrap(String text, FontMetrics fm, int maxW) {
        List<String> out = new ArrayList<>();
        for (String para : text.split("\n", -1)) {
            StringBuilder cur = new StringBuilder();
            for (String word : para.split(" ", -1)) {
                while (fm.stringWidth(word) > maxW) {          // mot trop long : on le coupe
                    if (cur.length() > 0) { out.add(cur.toString()); cur.setLength(0); }
                    int n = 1;
                    while (n < word.length() && fm.stringWidth(word.substring(0, n + 1)) <= maxW) n++;
                    out.add(word.substring(0, n));
                    word = word.substring(n);
                }
                String trial = cur.length() == 0 ? word : cur + " " + word;
                if (fm.stringWidth(trial) <= maxW) {
                    cur.setLength(0);
                    cur.append(trial);
                } else {
                    out.add(cur.toString());
                    cur.setLength(0);
                    cur.append(word);
                }
            }
            out.add(cur.toString());
        }
        return out;
    }

    // ---------- dessin ----------
    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setColor(Theme.BG);
        g2.fillRect(0, 0, getWidth(), getHeight());

        if (getWidth() != layoutWidth) layoutAll(getWidth());
        FontMetrics body = g2.getFontMetrics(bodyFont);
        FontMetrics small = g2.getFontMetrics(smallFont);
        FontMetrics name = g2.getFontMetrics(nameFont);
        Rectangle clip = g2.getClipBounds();

        for (Entry e : entries) {
            if (clip != null && (e.y + e.bubbleH < clip.y || e.y > clip.y + clip.height)) continue;

            if (e.kind == Kind.SYSTEM) {
                int x = (getWidth() - e.bubbleW) / 2;
                g2.setColor(Theme.SURFACE);
                g2.fill(new RoundRectangle2D.Float(x, e.y, e.bubbleW, e.bubbleH, 16, 16));
                g2.setFont(smallFont);
                g2.setColor(Theme.MUTED);
                int ty = e.y + 5;
                for (String l : e.lines) {
                    int lx = x + (e.bubbleW - small.stringWidth(l)) / 2;
                    g2.drawString(l, lx, ty + small.getAscent());
                    ty += small.getHeight();
                }
                continue;
            }

            boolean mine = e.kind == Kind.MINE;
            int x = mine ? getWidth() - MARGIN - e.bubbleW : MARGIN;
            RoundRectangle2D.Float shape = new RoundRectangle2D.Float(x, e.y, e.bubbleW, e.bubbleH, 18, 18);
            boolean plainMine = mine && !e.priv;
            if (e.priv) {
                g2.setColor(PRIV_BG);
                g2.fill(shape);
                g2.setColor(PRIV_BORDER);
                g2.draw(new RoundRectangle2D.Float(x, e.y, e.bubbleW - 1, e.bubbleH - 1, 18, 18));
            } else if (mine) {
                g2.setColor(Theme.PRIMARY);
                g2.fill(shape);
            } else {
                g2.setColor(Theme.SURFACE);
                g2.fill(shape);
                g2.setColor(Theme.BORDER);
                g2.draw(new RoundRectangle2D.Float(x, e.y, e.bubbleW - 1, e.bubbleH - 1, 18, 18));
            }

            int ty = e.y + PAD_Y;
            if (e.header != null) {
                g2.setFont(nameFont);
                g2.setColor(e.priv ? PRIV_HEADER : Theme.PRIMARY_SOFT);
                g2.drawString(e.header, x + PAD_X, ty + name.getAscent());
                ty += name.getHeight() + 2;
            }
            g2.setFont(bodyFont);
            g2.setColor(plainMine ? Color.WHITE : Theme.TEXT);
            for (String l : e.lines) {
                g2.drawString(l, x + PAD_X, ty + body.getAscent());
                ty += body.getHeight();
            }
            g2.setFont(smallFont);
            g2.setColor(plainMine ? new Color(255, 255, 255, 190) : Theme.MUTED);
            g2.drawString(e.time, x + e.bubbleW - PAD_X - small.stringWidth(e.time), ty + 2 + small.getAscent());
        }
        g2.dispose();
    }

    // ---------- Scrollable ----------
    @Override
    public Dimension getPreferredSize() {
        Container p = getParent();
        int w = p instanceof JViewport ? p.getWidth() : 600;
        if (w <= 0) w = 600;
        if (w != layoutWidth) layoutAll(w);
        return new Dimension(w, Math.max(totalHeight, 1));
    }

    @Override public Dimension getPreferredScrollableViewportSize() { return new Dimension(500, 400); }
    @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 24; }
    @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Math.max(r.height - 30, 30); }
    @Override public boolean getScrollableTracksViewportWidth() { return true; }
    @Override public boolean getScrollableTracksViewportHeight() {
        return getParent() instanceof JViewport && getParent().getHeight() > getPreferredSize().height;
    }
}