package game.windows.buildingPanels;

import game.engine.Game;
import game.engine.buildings.misc.GrowthTube;
import game.engine.buildings.misc.Utopilab;
import game.engine.colonist.ColonistGen;
import game.engine.colonist.ColonistTaste;
import game.engine.colonist.UtopianDesign;
import game.engine.colonist.personality.PersonalityTraits;
import game.engine.colonist.personality.Quirk;
import game.engine.inventory.items.consumable.food.Flavour;

import javax.swing.*;
import java.awt.*;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Utopilab panel: design a utopian (name, sex, sexuality, traits, tastes, quirks), see what the creator points cost,
 * and start growing them in a free tube.
 */
public class UtopilabPanel extends BuildingStatPanel {

    private static final String[] SEXES = {"M", "F"};
    private static final String[] SEXUALITIES = {"Straight", "Gay", "Bi"};
    private static final char[] SEXUALITY_CODES = {'S', 'G', 'B'};

    // game is set before super(); the rest are assigned in buildContent(), which runs inside super()
    private final Game game;
    private Utopilab lab;
    private ColonistGen names;
    private JTextField nameField;
    private JComboBox<String> sexBox;
    private JComboBox<String> sexualityBox;
    private Map<PersonalityTraits, JSlider> sliders;
    private Map<PersonalityTraits, JLabel> values;
    private Map<Flavour, JSlider> tasteSliders;
    private Map<Quirk, JCheckBox> quirkBoxes;
    private JLabel pointsLabel;
    private JLabel priceLabel;
    private JLabel creditsLabel;
    private JLabel reasonLabel;
    private JButton createButton;
    private JPanel tubeList;

    public UtopilabPanel(Utopilab lab, Game game) {
        this.game = game;
        super(lab);
        refresh();
    }

    @Override
    protected void buildContent() {
        lab = (Utopilab) building;
        names = new ColonistGen(game.getColony());

        add(makeHeader("Design a utopian"));
        add(Box.createVerticalStrut(4));
        add(basicsRow());
        add(makeRow("  Comes out aged " + UtopianDesign.START_AGE + ", unemployed."));

        addSection("Personality (below 0 gives points back)");
        sliders = new EnumMap<>(PersonalityTraits.class);
        values = new EnumMap<>(PersonalityTraits.class);
        for (PersonalityTraits t : PersonalityTraits.values()) add(traitRow(t));

        addSection("Tastes (free: how much they like each flavour)");
        tasteSliders = new EnumMap<>(Flavour.class);
        for (Flavour f : Flavour.values()) add(tasteRow(f));

        addSection("Quirks (free: pick " + UtopianDesign.QUIRKS + ")");
        add(quirkGrid());

        addSection("Cost");
        pointsLabel = makeRow("");
        priceLabel = makeRow("");
        creditsLabel = makeRow("");
        add(pointsLabel);
        add(priceLabel);
        add(creditsLabel);
        add(makeRow("  Bought points: " + UtopianDesign.POINT_BASE_PRICE + " credits each, +"
                + UtopianDesign.PRICE_STEP + " every " + UtopianDesign.PRICE_STEP_POINTS + " points"));

        JCheckBox requireHome = new JCheckBox("Require a free home", lab.isRequireHome());
        requireHome.setAlignmentX(LEFT_ALIGNMENT);
        requireHome.setOpaque(false);
        requireHome.addActionListener(e -> {
            lab.setRequireHome(requireHome.isSelected());
            refresh();
        });
        add(Box.createVerticalStrut(4));
        add(requireHome);

        JPanel createRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        createRow.setOpaque(false);
        createRow.setAlignmentX(LEFT_ALIGNMENT);
        createButton = new JButton("Create");
        createButton.addActionListener(e -> create());
        reasonLabel = makeRow("");
        createRow.add(createButton);
        createRow.add(reasonLabel);
        createRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, createRow.getPreferredSize().height));
        add(Box.createVerticalStrut(4));
        add(createRow);

        addSection("Growth tubes");
        tubeList = new JPanel();
        tubeList.setLayout(new BoxLayout(tubeList, BoxLayout.Y_AXIS));
        tubeList.setOpaque(false);
        tubeList.setAlignmentX(LEFT_ALIGNMENT);
        add(tubeList);
    }

    private JPanel basicsRow() {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        row.setOpaque(false);
        row.setAlignmentX(LEFT_ALIGNMENT);
        sexBox = new JComboBox<>(SEXES);
        sexualityBox = new JComboBox<>(SEXUALITIES);
        nameField = new JTextField(names.randomName('M'), 10);
        JButton random = new JButton("Random");
        random.addActionListener(e -> nameField.setText(names.randomName(selectedSex())));
        row.add(new JLabel("Name"));
        row.add(nameField);
        row.add(random);
        row.add(sexBox);
        row.add(sexualityBox);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
        return row;
    }

    private JPanel traitRow(PersonalityTraits trait) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        row.setOpaque(false);
        row.setAlignmentX(LEFT_ALIGNMENT);
        JLabel name = makeRow(String.format("  %-12s", trait.name().charAt(0) + trait.name().substring(1).toLowerCase()));
        JSlider slider = new JSlider(UtopianDesign.TRAIT_MIN, UtopianDesign.TRAIT_MAX, 0);
        JLabel value = makeRow("   0");
        slider.addChangeListener(e -> onSlider(trait));
        sliders.put(trait, slider);
        values.put(trait, value);
        row.add(name);
        row.add(slider);
        row.add(value);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
        return row;
    }

    private JPanel tasteRow(Flavour flavour) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        row.setOpaque(false);
        row.setAlignmentX(LEFT_ALIGNMENT);
        JLabel name = makeRow(String.format("  %-12s", flavour.name().charAt(0) + flavour.name().substring(1).toLowerCase()));
        JSlider slider = new JSlider(ColonistTaste.MIN, ColonistTaste.MAX, 0);
        JLabel value = makeRow("   0");
        slider.addChangeListener(e -> value.setText(String.format("%4d", slider.getValue())));
        tasteSliders.put(flavour, slider);
        row.add(name);
        row.add(slider);
        row.add(value);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
        return row;
    }

    /** A tickbox per quirk, two to a row; its description is the tooltip. */
    private JPanel quirkGrid() {
        JPanel grid = new JPanel(new GridLayout(0, 2, 8, 0));
        grid.setOpaque(false);
        grid.setAlignmentX(LEFT_ALIGNMENT);
        quirkBoxes = new EnumMap<>(Quirk.class);
        for (Quirk q : Quirk.values()) {
            JCheckBox box = new JCheckBox(q.label());
            box.setOpaque(false);
            box.setToolTipText(q.description());
            box.addActionListener(e -> onQuirk(box));
            quirkBoxes.put(q, box);
            grid.add(box);
        }
        grid.setMaximumSize(new Dimension(Integer.MAX_VALUE, grid.getPreferredSize().height));
        return grid;
    }

    /** No more than {@link UtopianDesign#QUIRKS}: a tick past that is undone. */
    private void onQuirk(JCheckBox box) {
        if (box.isSelected() && tickedQuirks().size() > UtopianDesign.QUIRKS) box.setSelected(false);
        refresh();
    }

    private Set<Quirk> tickedQuirks() {
        Set<Quirk> ticked = EnumSet.noneOf(Quirk.class);
        quirkBoxes.forEach((q, b) -> { if (b.isSelected()) ticked.add(q); });
        return ticked;
    }

    /** Keeps the design within the lab's point cap: a slider can't go past what's left. */
    private void onSlider(PersonalityTraits trait) {
        int over = design().pointsUsed() - lab.getPointCap();
        JSlider slider = sliders.get(trait);
        if (over > 0) {
            slider.setValue(slider.getValue() - over); // fires again, now within the cap
            return;
        }
        values.get(trait).setText(String.format("%4d", slider.getValue()));
        refresh();
    }

    private char selectedSex() { return SEXES[sexBox.getSelectedIndex()].charAt(0); }

    private UtopianDesign design() {
        Map<PersonalityTraits, Integer> traits = new EnumMap<>(PersonalityTraits.class);
        sliders.forEach((t, s) -> traits.put(t, s.getValue()));
        Map<Flavour, Integer> likes = new EnumMap<>(Flavour.class);
        tasteSliders.forEach((f, s) -> likes.put(f, s.getValue()));
        return new UtopianDesign(nameField.getText().trim(), selectedSex(),
                SEXUALITY_CODES[sexualityBox.getSelectedIndex()], traits, new ColonistTaste(likes), tickedQuirks());
    }

    /** Why Create is off right now, or null if it can go ahead. */
    private String blocker(UtopianDesign d) {
        if (d.getName().isEmpty()) return "Needs a name";
        if (!d.fitsCap(lab.getPointCap())) return "Over the point cap";
        if (!d.hasAllQuirks()) return "Pick " + UtopianDesign.QUIRKS + " quirks";
        if (lab.getFreeTube() == null) return "No free tube";
        if (lab.isRequireHome() && game.findFreeHome() == null) return "No free home";
        if (game.getColony().getTreasury().getPlayerPool() < d.totalPrice()) return "Not enough credits";
        return null;
    }

    private void create() {
        UtopianDesign d = design();
        if (blocker(d) != null) return;
        GrowthTube tube = lab.getFreeTube();
        if (!game.getColony().getTreasury().spend(d.totalPrice(), "Utopilab: " + d.getName())) return;
        tube.start(d, game.getEventBus(), game.getClock().getTick());
        nameField.setText(names.randomName(selectedSex()));
        sliders.values().forEach(s -> s.setValue(0));
        tasteSliders.values().forEach(s -> s.setValue(0));
        quirkBoxes.values().forEach(b -> b.setSelected(false));
        refresh();
    }

    @Override
    public void refresh() {
        UtopianDesign d = design();
        pointsLabel.setText(String.format("  Points used %d / %d   given back %d   bought %d",
                d.pointsUsed(), lab.getPointCap(), d.refunds(), d.boughtPoints()));
        priceLabel.setText(String.format("  Price %d = %d + %d for bought points",
                d.totalPrice(), UtopianDesign.BASE_PRICE, d.boughtPointCost()));
        creditsLabel.setText("  Your credits: " + game.getColony().getTreasury().getPlayerPool());

        String blocker = blocker(d);
        createButton.setEnabled(blocker == null);
        reasonLabel.setText(blocker == null ? "" : blocker);

        long now = game.getClock().getTick();
        tubeList.removeAll();
        int i = 1;
        for (GrowthTube tube : lab.getTubes()) tubeList.add(makeRow("  Tube " + i++ + ": " + tube.getStatus(now)));

        revalidate();
        repaint();
    }

    private void addSection(String title) {
        add(Box.createVerticalStrut(8));
        add(makeSeparator());
        add(Box.createVerticalStrut(8));
        add(makeHeader(title));
        add(Box.createVerticalStrut(4));
    }
}
