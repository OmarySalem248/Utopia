package game.windows;

import game.engine.Game;
import game.engine.colonist.Colonist;
import game.engine.event.timeline.Category;
import game.engine.event.timeline.Importance;
import game.engine.event.timeline.Timeline;
import game.engine.event.timeline.TimelineEntry;
import game.engine.time.GameTime;
import game.engine.time.TickListener;

import javax.swing.*;
import java.awt.*;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The colonists' timeline, newest first, filtered by importance and by category (a tick box per
 * level / category) and by Utopian: all of them, or the one picked in the colonist window's dropdown.
 * With {@code minuteOnly} it is the Advanced Timeline: Minute entries only, no importance boxes.
 */
public class TimelinePanel extends JPanel implements TickListener {

    private static final int MAX_ROWS = 300;

    private final Timeline timeline;
    private final ColonistsWindow colonists;
    private final boolean minuteOnly;
    private final Map<Importance, JCheckBox> levelBoxes = new EnumMap<>(Importance.class);
    private final Map<Category, JCheckBox> categoryBoxes = new EnumMap<>(Category.class);
    private final JRadioButton currentOnly = new JRadioButton("Current Utopian");
    private final DefaultListModel<TimelineEntry> model = new DefaultListModel<>();

    /** @param colonists "Current Utopian" follows the Utopian picked in its dropdown */
    public TimelinePanel(Game game, ColonistsWindow colonists, boolean minuteOnly) {
        super(new BorderLayout(0, 5));
        this.timeline = game.getTimeline();
        this.colonists = colonists;
        this.minuteOnly = minuteOnly;
        setBorder(BorderFactory.createTitledBorder(minuteOnly ? "Advanced Timeline" : "Timeline"));

        JPanel filters = new JPanel();
        filters.setLayout(new BoxLayout(filters, BoxLayout.Y_AXIS));
        if (!minuteOnly) {
            JPanel checks = new JPanel(new GridLayout(0, 3));
            checks.setBorder(BorderFactory.createTitledBorder("Importance"));
            for (Importance level : Importance.values()) {
                if (level == Importance.MINUTE) continue; // has its own Advanced Timeline
                JCheckBox box = new JCheckBox(level.toString(), true);
                box.addActionListener(e -> refresh());
                levelBoxes.put(level, box);
                checks.add(box);
            }
            filters.add(checks);
        }
        JPanel categoryChecks = new JPanel(new GridLayout(0, 3));
        categoryChecks.setBorder(BorderFactory.createTitledBorder("Category"));
        for (Category category : Category.values()) {
            JCheckBox box = new JCheckBox(category.toString(), true);
            box.addActionListener(e -> refresh());
            categoryBoxes.put(category, box);
            categoryChecks.add(box);
        }
        filters.add(categoryChecks);
        JRadioButton everyone = new JRadioButton("All Utopians", true);
        ButtonGroup who = new ButtonGroup();
        who.add(everyone);
        who.add(currentOnly);
        JPanel whoRow = new JPanel(new GridLayout(1, 2));
        whoRow.add(everyone);
        whoRow.add(currentOnly);
        filters.add(whoRow);
        add(filters, BorderLayout.NORTH);

        JList<TimelineEntry> list = new JList<>(model);
        list.setFont(new Font("Monospaced", Font.PLAIN, 12));
        add(new JScrollPane(list), BorderLayout.CENTER);
        if (!minuteOnly) setPreferredSize(new Dimension(480, 0));

        everyone.addActionListener(e -> refresh());
        currentOnly.addActionListener(e -> refresh());
        colonists.onSelectionChanged(this::refresh);
        game.getClock().addTickListener(this);
        refresh();
    }

    @Override
    public void onTick(GameTime time) {
        SwingUtilities.invokeLater(this::refresh);
    }

    private void refresh() {
        Colonist who = currentOnly.isSelected() ? colonists.getSelectedColonist() : null;
        if (currentOnly.isSelected() && who == null) { model.clear(); return; } // nobody picked
        Set<Importance> levels = EnumSet.noneOf(Importance.class);
        levelBoxes.forEach((level, box) -> { if (box.isSelected()) levels.add(level); });
        Set<Category> categories = EnumSet.noneOf(Category.class);
        categoryBoxes.forEach((category, box) -> { if (box.isSelected()) categories.add(category); });
        List<TimelineEntry> entries = minuteOnly ? timeline.minuteEntries(categories, who)
                                                 : timeline.entries(levels, categories, who);
        model.clear();
        model.addAll(entries.subList(0, Math.min(MAX_ROWS, entries.size())));
    }
}
