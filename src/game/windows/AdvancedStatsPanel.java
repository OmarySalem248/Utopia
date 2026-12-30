package game.windows;

import game.engine.Game;
import game.engine.colonist.Colonist;
import game.engine.colonist.career.WorkSchedule;
import game.engine.colonist.mood.Emotion;
import game.engine.colonist.mood.Mood;
import game.engine.colonist.mood.Moodlet;
import game.engine.colonist.personality.PersonalityTraits;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import game.engine.colonist.ActionManager;
import game.engine.colonist.ColonistAvatar;
import game.engine.colonist.desires.Desire;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * "Advanced Stats" view for the colonist selected in the Colonist Stats panel: personality,
 * mood (emotions and what is behind them), finances and wants, and a 24 x 7 grid to set their working hours.
 * Updated from ColonistsWindow on the Swing thread.
 */
public class AdvancedStatsPanel extends JPanel {

    private static final String[] DAYS = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
    private static final Font ROW_FONT = new Font("Monospaced", Font.PLAIN, 12);

    private final Game game;
    private Colonist colonist;

    private final JLabel header = new JLabel(" ");
    private final Map<PersonalityTraits, JLabel> traitValues = new EnumMap<>(PersonalityTraits.class);
    private final Map<PersonalityTraits, Bar> traitBars = new EnumMap<>(PersonalityTraits.class);
    private JLabel moodValue;
    private Bar moodBar;
    private JLabel moodWord;
    private final Map<Emotion, JLabel> emotionValues = new EnumMap<>(Emotion.class);
    private final Map<Emotion, Bar> emotionBars = new EnumMap<>(Emotion.class);
    private JTextArea moodletList;
    private final ScheduleGrid grid = new ScheduleGrid();

    public AdvancedStatsPanel(Game game) {
        this.game = game;
        setLayout(new BorderLayout());

        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        header.setFont(new Font("Monospaced", Font.BOLD, 14));
        header.setAlignmentX(LEFT_ALIGNMENT);
        content.add(header);
        content.add(Box.createVerticalStrut(8));

        JPanel columns = new JPanel(new GridLayout(1, 4, 12, 0));
        columns.setAlignmentX(LEFT_ALIGNMENT);
        columns.add(buildPersonalitySection());
        columns.add(buildMoodSection());
        columns.add(buildFinancesSection());
        columns.add(buildWantsSection());
        columns.setMaximumSize(new Dimension(Integer.MAX_VALUE, columns.getPreferredSize().height));
        content.add(columns);
        content.add(Box.createVerticalStrut(12));

        content.add(buildScheduleSection());
        add(new JScrollPane(content), BorderLayout.CENTER);
    }

    /** Show {@code selected} (null: nothing). Called every tick, so it only updates values. */
    public void showColonist(Colonist selected) {
        colonist = selected;
        if (selected == null) {
            header.setText(" ");
            grid.repaint();
            return;
        }
        header.setText(selected.getName() + "  (" + selected.getProfession().getName() + ")");
        refreshPersonality();
        refreshMood();
        refreshFinances();
        refreshWants();
        grid.repaint(); // current-hour outline moves with the clock
    }

    // ----- Personality -----

    private JPanel buildPersonalitySection() {
        JPanel section = section("Personality");
        for (PersonalityTraits trait : PersonalityTraits.values()) {
            JLabel value = new JLabel("0");
            Bar bar = new Bar(-100, 100);
            traitValues.put(trait, value);
            traitBars.put(trait, bar);
            section.add(statRow(titleCase(trait.name()), value, bar));
        }
        return section;
    }

    private void refreshPersonality() {
        for (PersonalityTraits trait : PersonalityTraits.values()) {
            int v = colonist.getPersonality().getTrait(trait);
            traitValues.get(trait).setText(String.valueOf(v));
            traitBars.get(trait).setValue(v);
        }
    }

    // ----- Mood: overall, each emotion, and the moodlets behind them -----

    private JPanel buildMoodSection() {
        JPanel section = section("Mood");
        moodWord = new JLabel(" ");
        moodWord.setFont(ROW_FONT);
        moodWord.setAlignmentX(LEFT_ALIGNMENT);
        section.add(moodWord);
        moodValue = new JLabel("0");
        moodBar = new Bar(-Mood.NEUTRAL, 100 - Mood.NEUTRAL); // filled from neutral, either way
        section.add(statRow("Overall", moodValue, moodBar));
        for (Emotion e : Emotion.values()) {
            JLabel value = new JLabel("0");
            Bar bar = new Bar(0, 100, e.isNegative());
            emotionValues.put(e, value);
            emotionBars.put(e, bar);
            section.add(statRow(e.label(), value, bar));
        }
        moodletList = new JTextArea(6, 24);
        moodletList.setEditable(false);
        moodletList.setFont(ROW_FONT);
        JScrollPane scroll = new JScrollPane(moodletList);
        scroll.setAlignmentX(LEFT_ALIGNMENT);
        section.add(scroll);
        return section;
    }

    private void refreshMood() {
        Mood mood = colonist.getMood();
        moodWord.setText(mood.describe());
        moodValue.setText(String.valueOf(mood.overall()));
        moodBar.setValue(mood.overall() - Mood.NEUTRAL);
        for (Emotion e : Emotion.values()) {
            emotionValues.get(e).setText(String.valueOf(mood.level(e)));
            emotionBars.get(e).setValue(mood.level(e));
        }
        StringBuilder text = new StringBuilder();
        long now = mood.countedAt();
        for (Moodlet m : mood.active()) {
            StringBuilder effects = new StringBuilder();
            for (Emotion e : Emotion.values()) {
                long points = Math.round(m.strengthAt(e, now));
                if (points > 0) effects.append(effects.isEmpty() ? "" : ", ").append(e.label()).append(" +").append(points);
            }
            if (effects.isEmpty()) continue; // all but faded
            text.append(m).append('\n').append("  ").append(effects)
                    .append("  (").append((m.ticksLeft(now) + 59) / 60).append("h left)\n");
        }
        // Only when it changed, so scrolling isn't reset every tick
        if (!moodletList.getText().contentEquals(text)) {
            moodletList.setText(text.toString());
            moodletList.setCaretPosition(0);
        }
    }

    // ----- Finances -----

    private JLabel walletValue;
    private JLabel payValue;
    private JLabel unpaidValue;
    private JTextArea walletLog;

    private JPanel buildFinancesSection() {
        JPanel section = section("Finances");
        walletValue = financeRow(section);
        payValue = financeRow(section);
        unpaidValue = financeRow(section);
        walletLog = new JTextArea(6, 24);
        walletLog.setEditable(false);
        walletLog.setFont(ROW_FONT);
        JScrollPane scroll = new JScrollPane(walletLog);
        scroll.setAlignmentX(LEFT_ALIGNMENT);
        section.add(scroll);
        return section;
    }

    private static JLabel financeRow(JPanel section) {
        JLabel label = new JLabel(" ");
        label.setFont(ROW_FONT);
        label.setAlignmentX(LEFT_ALIGNMENT);
        section.add(label);
        return label;
    }

    private void refreshFinances() {
        walletValue.setText("Wallet: " + colonist.getWallet().getBalance() + " credits");
        payValue.setText("Pay: " + game.getColony().getTreasury().hourlyPay(colonist) + " credits/hour");
        unpaidValue.setText("Unpaid hours: " + colonist.getUnpaidHours());
        String log = String.join("\n", colonist.getWallet().recent());
        if (!log.equals(walletLog.getText())) walletLog.setText(log);
    }

    // ----- Wants (desires: indefinite mental notes) -----

    private JTextArea wantsList;

    private JPanel buildWantsSection() {
        JPanel section = section("Wants");
        wantsList = new JTextArea(8, 24);
        wantsList.setEditable(false);
        wantsList.setFont(ROW_FONT);
        JScrollPane scroll = new JScrollPane(wantsList);
        scroll.setAlignmentX(LEFT_ALIGNMENT);
        section.add(scroll);
        return section;
    }

    private void refreshWants() {
        ActionManager am = null;
        for (ColonistAvatar a : new ArrayList<>(game.getMap().getAvatars())) {
            if (a.getColonist() == colonist) { am = a.getActionManager(); break; }
        }
        StringBuilder sb = new StringBuilder();
        if (am != null) {
            long now = game.getClock().getTick();
            List<Desire> wants = am.getMemory().getDesires().all();
            if (wants.isEmpty()) sb.append("(nothing)");
            for (Desire d : wants) {
                sb.append(d.describe()).append("\n  urgency ").append(d.urgency(now));
                if (d.getCooldownUntil() > now) sb.append(", gave up for now");
                sb.append('\n');
            }
        }
        String text = sb.toString();
        if (!text.equals(wantsList.getText())) wantsList.setText(text);
    }

    // ----- Work timetable -----

    private JPanel buildScheduleSection() {
        JPanel section = section("Working hours (click or drag to change)");
        grid.setAlignmentX(LEFT_ALIGNMENT);
        section.add(grid);
        section.add(Box.createVerticalStrut(6));

        JButton reset = new JButton("Reset to profession default");
        reset.setAlignmentX(LEFT_ALIGNMENT);
        reset.addActionListener(e -> {
            if (colonist == null) return;
            colonist.setSchedule(colonist.getProfession().defaultSchedule());
            grid.repaint();
        });
        section.add(reset);
        section.add(Box.createVerticalStrut(4));
        JLabel note = new JLabel("Farmers only go in during these hours when something on the farm is due.");
        note.setFont(new Font("SansSerif", Font.ITALIC, 11));
        note.setAlignmentX(LEFT_ALIGNMENT);
        section.add(note);
        return section;
    }

    /** 7 rows (weekdays) x 24 columns (hours); filled = working. Click toggles, drag paints. */
    private class ScheduleGrid extends JComponent {
        private static final int CELL = 18;
        private static final int LEFT = 36;
        private static final int TOP = 16;
        private boolean paintValue; // what a drag paints: the opposite of the first cell pressed

        ScheduleGrid() {
            Dimension size = new Dimension(LEFT + 24 * CELL + 1, TOP + 7 * CELL + 1);
            setPreferredSize(size);
            setMaximumSize(size);
            MouseAdapter mouse = new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) {
                    WorkSchedule s = schedule();
                    int[] cell = cellAt(e.getPoint());
                    if (s == null || cell == null) return;
                    paintValue = !s.isWorking(cell[0], cell[1]);
                    apply(cell);
                }
                @Override public void mouseDragged(MouseEvent e) {
                    int[] cell = cellAt(e.getPoint());
                    if (cell != null) apply(cell);
                }
            };
            addMouseListener(mouse);
            addMouseMotionListener(mouse);
        }

        private WorkSchedule schedule() { return colonist != null ? colonist.getSchedule() : null; }

        private void apply(int[] cell) {
            WorkSchedule s = schedule();
            if (s == null) return;
            s.setHour(cell[0], cell[1], paintValue);
            repaint();
        }

        /** {weekday, hour} under the point, or null outside the grid. */
        private int[] cellAt(Point p) {
            int hour = (p.x - LEFT) / CELL;
            int day = (p.y - TOP) / CELL;
            if (p.x < LEFT || p.y < TOP || hour < 0 || hour >= 24 || day < 0 || day >= 7) return null;
            return new int[]{day, hour};
        }

        @Override
        protected void paintComponent(Graphics g) {
            WorkSchedule s = schedule();
            g.setFont(new Font("Monospaced", Font.PLAIN, 10));
            for (int h = 0; h < 24; h += 3) {
                g.setColor(Color.DARK_GRAY);
                g.drawString(String.valueOf(h), LEFT + h * CELL + 2, TOP - 4);
            }
            for (int d = 0; d < 7; d++) {
                g.setColor(Color.DARK_GRAY);
                g.drawString(DAYS[d], 2, TOP + d * CELL + CELL - 5);
                for (int h = 0; h < 24; h++) {
                    int x = LEFT + h * CELL, y = TOP + d * CELL;
                    g.setColor(s != null && s.isWorking(d, h) ? new Color(70, 130, 180) : new Color(235, 235, 235));
                    g.fillRect(x, y, CELL, CELL);
                    g.setColor(Color.GRAY);
                    g.drawRect(x, y, CELL, CELL);
                }
            }
            // Now
            int x = LEFT + game.getClock().getHour() * CELL, y = TOP + game.getClock().getWeekday() * CELL;
            g.setColor(Color.RED);
            g.drawRect(x, y, CELL, CELL);
            g.drawRect(x + 1, y + 1, CELL - 2, CELL - 2);
        }
    }

    // ----- Helpers -----

    private static JPanel section(String title) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setAlignmentX(LEFT_ALIGNMENT);
        JLabel h = new JLabel(title);
        h.setFont(new Font("Monospaced", Font.BOLD, 12));
        h.setAlignmentX(LEFT_ALIGNMENT);
        p.add(h);
        p.add(Box.createVerticalStrut(4));
        return p;
    }

    private static JPanel statRow(String name, JLabel value, Bar bar) {
        JPanel row = new JPanel(new BorderLayout(6, 0));
        row.setAlignmentX(LEFT_ALIGNMENT);
        JLabel label = new JLabel(name);
        label.setFont(ROW_FONT);
        label.setPreferredSize(new Dimension(95, 16));
        value.setFont(ROW_FONT);
        value.setPreferredSize(new Dimension(35, 16));
        row.add(label, BorderLayout.WEST);
        row.add(bar, BorderLayout.CENTER);
        row.add(value, BorderLayout.EAST);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 20));
        return row;
    }

    private static String titleCase(String s) {
        return s.charAt(0) + s.substring(1).toLowerCase();
    }

    /** A thin bar for a value in [min, max]; green above zero, red below (filled from zero). */
    private static class Bar extends JComponent {
        private final int min, max;
        private int value;

        private final boolean bad; // red even above zero

        Bar(int min, int max) { this(min, max, false); }

        Bar(int min, int max, boolean bad) {
            this.bad = bad;
            this.min = min;
            this.max = max;
            setPreferredSize(new Dimension(80, 10));
        }

        void setValue(int v) {
            if (v != value) {
                value = v;
                repaint();
            }
        }

        @Override
        protected void paintComponent(Graphics g) {
            int w = getWidth(), h = getHeight(), top = Math.max(0, (h - 10) / 2);
            g.setColor(new Color(225, 225, 225));
            g.fillRect(0, top, w, 10);
            int zero = (int) ((long) (0 - min) * w / (max - min));
            int at = (int) ((long) (Math.clamp(value, min, max) - min) * w / (max - min));
            g.setColor(value >= 0 && !bad ? new Color(90, 170, 90) : new Color(200, 80, 80));
            g.fillRect(Math.min(zero, at), top, Math.abs(at - zero), 10);
        }
    }
}
