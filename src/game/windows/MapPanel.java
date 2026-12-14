package game.windows;

import game.engine.buildings.Dwelling;
import game.engine.buildings.EmployingBuilding;
import game.engine.colonist.Colonist;
import game.engine.colonist.ColonistAvatar;
import game.engine.environment.EnviroObject;
import game.engine.environment.EnviroType;
import game.engine.Game;
import game.engine.modes.AssignMode;
import game.engine.time.GameClock;
import game.engine.map.GameMap;
import game.engine.map.tiles.Tile;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

public class MapPanel extends JPanel {

    private static final int CELL    = 48;
    private static final int PADDING = 10;

    private final GameMap map;
    private final Game game;
    private final GameWindow parentWindow;
    private final GameClock clock;
    private Tile selected = null;

    private int offsetX = 0, offsetY = 0;
    private Point dragStart;
    private int dragOriginX, dragOriginY;

    public MapPanel(Game game, GameWindow parentWindow, GameClock clock) {
        this.map          = game.getMap();
        this.game         = game;
        this.parentWindow = parentWindow;
        this.clock        = clock;

        setBackground(new Color(0x1C1C2E));
        setBorder(BorderFactory.createTitledBorder("Map"));

        // Repaint every tick so avatars move smoothly
        clock.addTickListener((time) -> repaint());

        MouseAdapter mouse = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                dragStart   = e.getPoint();
                dragOriginX = offsetX;
                dragOriginY = offsetY;
            }
            @Override public void mouseDragged(MouseEvent e) {
                offsetX = dragOriginX + (e.getX() - dragStart.x);
                offsetY = dragOriginY + (e.getY() - dragStart.y);
                repaint();
            }
            @Override public void mouseReleased(MouseEvent e) {
                if (dragStart == null) return;
                boolean wasDrag = Math.abs(e.getX() - dragStart.x) > 4
                        || Math.abs(e.getY() - dragStart.y) > 4;
                if (!wasDrag) {
                    int col = (e.getX() - PADDING - offsetX) / CELL;
                    int row = (e.getY() - PADDING - offsetY) / CELL;
                    Tile t = map.getTile(col, row);
                    if (t != null && game.getAssignMode().isActive()) {
                        // Assign mode: a workplace (or home) click assigns; anything else is ignored (Esc / Cancel leaves)
                        boolean home = game.getAssignMode().getTarget() == AssignMode.Target.HOME;
                        if (!home && t.getBuilding() instanceof EmployingBuilding workplace) {
                            parentWindow.getColonistWindow().assignFromMap(workplace);
                        } else if (home && t.getBuilding() instanceof Dwelling dwelling) {
                            parentWindow.getColonistWindow().moveInFromMap(dwelling);
                        }
                    } else if (t != null) {
                        selected = t;
                        repaint();
                        new TileWindow(game, t, parentWindow);
                    }
                }
                dragStart = null;
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);

        // Escape leaves assign mode
        registerKeyboardAction(e -> {
                    if (!game.getAssignMode().isActive()) return;
                    game.getAssignMode().exit();
                    parentWindow.getColonistWindow().updateColonistStats();
                    repaint();
                },
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

        Colonist assignee = game.getAssignMode().isActive() ? game.getAssignMode().getColonist() : null;
        boolean pickingHome = game.getAssignMode().getTarget() == AssignMode.Target.HOME;

        // --- Draw tiles ---
        for (int row = 0; row < map.rows; row++) {
            for (int col = 0; col < map.cols; col++) {
                Tile tile = map.getTile(col, row);
                if (tile == null) continue;
                int x = PADDING + offsetX + col * CELL;
                int y = PADDING + offsetY + row * CELL;

                // Cell background
                g2.setColor(new Color(0x2A2A45));
                g2.fillRect(x, y, CELL, CELL);

                // Build mode highlight on empty tiles
                if (game.getBuildMode().isActive() && !tile.hasBuilding() && !tile.hasEnviro()) {
                    g2.setColor(new Color(100, 200, 100, 40));
                    g2.fillRect(x, y, CELL, CELL);
                    g2.setColor(new Color(100, 200, 100, 120));
                    g2.setStroke(new BasicStroke(1.5f));
                    g2.drawRect(x, y, CELL, CELL);
                    g2.setStroke(new BasicStroke(1f));
                }

                // Assign mode highlight: blue on workplaces (or homes) that would take this Utopian, dim red on the rest
                Boolean ok = null;
                if (assignee != null && !pickingHome && tile.getBuilding() instanceof EmployingBuilding workplace) {
                    ok = workplace.canAssign(assignee) && workplace.hasVacancy();
                } else if (assignee != null && pickingHome && tile.getBuilding() instanceof Dwelling dwelling) {
                    ok = dwelling.hasRoom() || assignee.getDwelling() == dwelling;
                }
                if (ok != null) {
                    g2.setColor(ok ? new Color(90, 160, 255, 60) : new Color(220, 80, 80, 35));
                    g2.fillRect(x, y, CELL, CELL);
                    g2.setColor(ok ? new Color(90, 160, 255, 160) : new Color(220, 80, 80, 90));
                    g2.setStroke(new BasicStroke(1.5f));
                    g2.drawRect(x, y, CELL, CELL);
                    g2.setStroke(new BasicStroke(1f));
                }

                // Building
                if (tile.hasBuilding()) {
                    Image img = tile.building.getImage();
                    if (img != null) {
                        g2.drawImage(img, x + 4, y + 4, CELL - 8, CELL - 8, null);
                    } else {
                        g2.setColor(new Color(0x7B3F00));
                        g2.fillRoundRect(x + 5, y + 5, CELL - 10, CELL - 10, 6, 6);
                        g2.setColor(Color.WHITE);
                        g2.setFont(new Font("Monospaced", Font.BOLD, 9));
                        FontMetrics fm = g2.getFontMetrics();
                        String name = tile.building.getName();
                        while (name.length() > 1 && fm.stringWidth(name) > CELL - 6)
                            name = name.substring(0, name.length() - 1);
                        g2.drawString(name, x + (CELL - fm.stringWidth(name)) / 2, y + CELL / 2 + fm.getAscent() / 2 - 2);
                    }

                    // WIP overlay for active build projects
                    if (tile.getBuildProject() != null && !tile.getBuildProject().isCompleted()) {
                        g2.setColor(new Color(255, 165, 0, 180));
                        g2.setFont(new Font("Monospaced", Font.BOLD, 8));
                        FontMetrics fm = g2.getFontMetrics();
                        String wip = "WIP";
                        g2.drawString(wip, x + (CELL - fm.stringWidth(wip)) / 2, y + CELL - 4);
                    }
                }

                // Environmental object (tree / regrowing tree)
                EnviroObject enviro = tile.getEnviro();
                if (enviro != null) {
                    boolean grown = enviro.getType() == EnviroType.TREE;
                    int size = grown ? CELL - 12 : CELL / 3;
                    int off = (CELL - size) / 2;
                    g2.setColor(new Color(0x5C3A1E)); // trunk
                    g2.fillRect(x + CELL / 2 - 2, y + CELL / 2, 4, CELL / 2 - 4);
                    g2.setColor(grown ? new Color(0x2E8B3A) : new Color(0x7CCB6A));
                    g2.fillOval(x + off, y + off - (grown ? 3 : 0), size, size);
                    // Damaged trees show how much is left
                    if (grown && enviro.getHealth() < enviro.getMaxHealth()) {
                        g2.setColor(new Color(0xE0B040));
                        int w = (CELL - 8) * enviro.getHealth() / enviro.getMaxHealth();
                        g2.fillRect(x + 4, y + CELL - 5, w, 2);
                    }
                }

                // Colonists on tile
                if (tile.getColonists().size() > 0 && !tile.hasBuilding()) {
                    for (ColonistAvatar avatar : tile.getColonists()) {
                        int cx = PADDING + offsetX + tile.col * CELL;
                        int cy = PADDING + offsetY + tile.row * CELL;

                        // Dot
                        g2.setColor(new Color(0xFFD700));
                        g2.fillOval(cx + CELL / 2 - 5, cy + CELL / 2 - 5, 10, 10);
                        g2.setColor(new Color(0xB8860B));
                        g2.drawOval(cx + CELL / 2 - 5, cy + CELL / 2 - 5, 10, 10);

                        // Name label just below the dot
                        g2.setColor(Color.WHITE);
                        g2.setFont(new Font("Monospaced", Font.PLAIN, 8));
                        FontMetrics fm = g2.getFontMetrics();
                        String name = avatar.getColonist().getName();
                        g2.drawString(name, cx + (CELL - fm.stringWidth(name)) / 2, cy + CELL / 2 + 14);
                    }
                }

                // Grid lines
                g2.setColor(new Color(255, 255, 255, 30));
                g2.drawRect(x, y, CELL, CELL);

                // Selection highlight
                if (tile == selected) {
                    g2.setColor(new Color(255, 220, 50, 200));
                    g2.setStroke(new BasicStroke(2f));
                    g2.drawRect(x + 1, y + 1, CELL - 2, CELL - 2);
                    g2.setStroke(new BasicStroke(1f));
                }
            }
        }

        // Clock display (top-left corner of panel)
        g2.setColor(new Color(255, 255, 255, 180));
        g2.setFont(new Font("Monospaced", Font.BOLD, 12));
        g2.drawString(String.format("Day %d  %02d:00", clock.getDay(), clock.getHour()), PADDING + 4, PADDING + 14);
        if (assignee != null) {
            g2.setColor(new Color(90, 160, 255));
            g2.drawString("Click a " + (pickingHome ? "home" : "workplace") + " for " + assignee.getName()
                    + "  (Esc to cancel)", PADDING + 4, PADDING + 30);
        }
    }
}