package view;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/** Zone de discussion : avatar, nom, heure et texte (style messagerie d'équipe). */
public class ChatView extends JComponent implements Scrollable {

    private enum Kind { MINE, OTHER, SYSTEM }

    private static class Entry {
        Kind kind;
        boolean priv;          // message privé
        String header;         // ligne du haut (auteur ou "Privé · ..."), peut être null
        String sender, time, text;
        List<String> lines = new ArrayList<>();
        int y, bubbleW, bubbleH;
    }

    private static final int MARGIN = 24, GAP = 12, PAD_Y = 6, AVATAR = 36, TEXT_GAP = 12, MAX_ENTRIES = 500;

    // Couleurs des messages privés (fond ambre très clair)
    private static final Color PRIV_BG     = new Color(0xFFF7E6);
    private static final Color PRIV_BORDER = new Color(0xF5D28A);
    private static final Color PRIV_HEADER = new Color(0xB7791F);

    private final Font bodyFont  = Theme.font(Font.PLAIN, 14);
    private final Font smallFont = Theme.font(Font.PLAIN, 11);
    private final Font nameFont  = Theme.font(Font.BOLD, 13);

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
        int textW = Math.max(120, width - 2 * MARGIN - AVATAR - TEXT_GAP);
        int y = MARGIN;

        for (Entry e : entries) {
            if (e.kind == Kind.SYSTEM) {
                e.lines = wrap(e.text, small, Math.max(100, width - 2 * MARGIN - 40));
                int w = 0;
                for (String l : e.lines) w = Math.max(w, small.stringWidth(l));
                e.bubbleW = w + 28;
                e.bubbleH = e.lines.size() * small.getHeight() + 10;
            } else {
                e.lines = wrap(e.text, body, textW);
                e.bubbleW = width - 2 * MARGIN;
                int content = name.getHeight() + 3 + e.lines.size() * body.getHeight();
                e.bubbleH = Math.max(AVATAR, content) + 2 * PAD_Y;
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
        g2.setColor(Theme.CARD);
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
            if (e.priv) {   // fond ambré pour les messages privés
                g2.setColor(PRIV_BG);
                g2.fill(new RoundRectangle2D.Float(MARGIN - 12, e.y - 2, e.bubbleW + 24, e.bubbleH + 4, 14, 14));
                g2.setColor(PRIV_BORDER);
                g2.draw(new RoundRectangle2D.Float(MARGIN - 12, e.y - 2, e.bubbleW + 23, e.bubbleH + 3, 14, 14));
            }

            Theme.drawAvatar(g2, e.sender, MARGIN, e.y + PAD_Y, AVATAR);

            int tx = MARGIN + AVATAR + TEXT_GAP;
            int ty = e.y + PAD_Y;
            String who = e.priv ? e.header : (mine ? "Moi" : e.sender);
            g2.setFont(nameFont);
            g2.setColor(e.priv ? PRIV_HEADER : Theme.TEXT);
            g2.drawString(who, tx, ty + name.getAscent());

            g2.setFont(smallFont);
            g2.setColor(Theme.MUTED);
            g2.drawString(e.time, getWidth() - MARGIN - small.stringWidth(e.time), ty + name.getAscent());
            ty += name.getHeight() + 3;

            g2.setFont(bodyFont);
            g2.setColor(Theme.TEXT);
            for (String l : e.lines) {
                g2.drawString(l, tx, ty + body.getAscent());
                ty += body.getHeight();
            }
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