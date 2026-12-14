package game.windows;

import game.engine.actions.colonyActions.AssignAction;
import game.engine.buildings.Dwelling;
import game.engine.buildings.EmployingBuilding;
import game.engine.modes.AssignMode;
import game.engine.colonist.Colonist;
import game.engine.colonist.career.profession.ProfessionRegistry;
import game.engine.Game;
import game.engine.government.ColonyLeadership;

import javax.swing.*;
import java.awt.*;

public class ColonistsWindow extends JPanel {

    private final Game game;
    private final ColonyLeadership leadership;
    private final RelationshipPanel relPanel;
    private final AdvancedStatsPanel statsPanel;

    private final JComboBox<Colonist> colonistDropdown;
    private final JLabel  buildingLabel;
    private final JButton assignButton;
    private final JButton unassignButton;
    private final JLabel  homeLabel;
    private final JButton moveInButton;
    private final JButton moveOutButton;
    private final JComboBox<String>   professionDropdown;

    private final JLabel occupationLabel;
    private JTextArea inventoryArea;
    private JTextArea deliveryArea;
    private final JLabel energyLabel;
    private final JLabel hungerLabel;
    private final JLabel hpLabel;
    private final JLabel ageLabel;
    private final JLabel creditsLabel;
    private final JLabel colonistUpdate;


    private final java.util.Set<Colonist> knownColonists = new java.util.HashSet<>();
    private boolean updatingDropdown           = false;
    private boolean updatingProfessionDropdown = false;

    public ColonistsWindow(Game game, RelationshipPanel relPanel, AdvancedStatsPanel statsPanel) {
        this.game       = game;
        this.leadership = game.getColony().getLeadership();
        this.relPanel   = relPanel;
        this.statsPanel = statsPanel;

        setLayout(new GridBagLayout());
        setPreferredSize(new Dimension(320, 0));
        setBorder(BorderFactory.createTitledBorder("Colonist Stats"));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 10, 5, 10);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 0.5;
        int row = 0;

        // Colonist dropdown
        colonistDropdown = new JComboBox<>();
        for (Colonist c : game.getColony().getColonists()) {
            colonistDropdown.addItem(c);
            knownColonists.add(c);
        }
        colonistDropdown.addActionListener(e -> updateColonistStats());

        // Stat labels
        Font statFont = new Font("Monospaced", Font.PLAIN, 14);
        occupationLabel = new JLabel(); occupationLabel.setFont(statFont);
        energyLabel     = new JLabel(); energyLabel.setFont(statFont);
        hungerLabel     = new JLabel(); hungerLabel.setFont(statFont);
        hpLabel         = new JLabel(); hpLabel.setFont(statFont);
        ageLabel        = new JLabel(); ageLabel.setFont(statFont);
        creditsLabel    = new JLabel(); creditsLabel.setFont(statFont);
        colonistUpdate  = new JLabel(); colonistUpdate.setFont(statFont);



        // Workplace: picked by clicking a building on the map (assign mode), like build mode
        buildingLabel  = new JLabel(); buildingLabel.setFont(statFont);
        assignButton   = new JButton("Assign on map");
        assignButton.addActionListener(e -> toggleAssignMode(AssignMode.Target.WORKPLACE));
        unassignButton = new JButton("Unassign");
        unassignButton.addActionListener(e -> assignTo(null));
        JPanel assignRow = new JPanel(new GridLayout(1, 2, 4, 0));
        assignRow.add(assignButton);
        assignRow.add(unassignButton);

        // Home: picked the same way, by clicking a dwelling on the map
        homeLabel     = new JLabel(); homeLabel.setFont(statFont);
        moveInButton  = new JButton("Move in on map");
        moveInButton.addActionListener(e -> toggleAssignMode(AssignMode.Target.HOME));
        moveOutButton = new JButton("Move out");
        moveOutButton.addActionListener(e -> moveOut());
        JPanel homeRow = new JPanel(new GridLayout(1, 2, 4, 0));
        homeRow.add(moveInButton);
        homeRow.add(moveOutButton);

        professionDropdown = new JComboBox<>();
        for (String profName : ProfessionRegistry.getAllNames()) professionDropdown.addItem(profName);
        professionDropdown.addActionListener(e -> { if (!updatingProfessionDropdown) changeColonistProfession(); });

        // Layout
        gbc.gridx = 0; gbc.gridy = row; add(new JLabel("Select Colonist:"), gbc);
        gbc.gridx = 1; add(colonistDropdown, gbc); row++;

        gbc.gridx = 0; gbc.gridy = row; add(new JLabel("Age:"), gbc);
        gbc.gridx = 1; add(ageLabel, gbc); row++;

        gbc.gridx = 0; gbc.gridy = row; add(new JLabel("Occupation:"), gbc);
        gbc.gridx = 1; add(occupationLabel, gbc); row++;

        gbc.gridx = 0; gbc.gridy = row; add(new JLabel("Energy:"), gbc);
        gbc.gridx = 1; add(energyLabel, gbc); row++;

        gbc.gridx = 0; gbc.gridy = row; add(new JLabel("Hunger:"), gbc);
        gbc.gridx = 1; add(hungerLabel, gbc); row++;

        gbc.gridx = 0; gbc.gridy = row; add(new JLabel("HP:"), gbc);
        gbc.gridx = 1; add(hpLabel, gbc); row++;

        gbc.gridx = 0; gbc.gridy = row; add(new JLabel("Credits:"), gbc);
        gbc.gridx = 1; add(creditsLabel, gbc); row++;

        gbc.gridx = 0; gbc.gridy = row; add(new JLabel("Assigned Building:"), gbc);
        gbc.gridx = 1; add(buildingLabel, gbc); row++;

        gbc.gridx = 0; gbc.gridy = row; gbc.gridwidth = 2; add(assignRow, gbc); row++;

        gbc.gridwidth = 1;
        gbc.gridx = 0; gbc.gridy = row; add(new JLabel("Home:"), gbc);
        gbc.gridx = 1; add(homeLabel, gbc); row++;

        gbc.gridx = 0; gbc.gridy = row; gbc.gridwidth = 2; add(homeRow, gbc); row++;

        gbc.gridx = 0; gbc.gridy = row; gbc.gridwidth = 2; add(colonistUpdate, gbc); row++;

        gbc.gridwidth = 1;
        gbc.gridx = 0; gbc.gridy = row; add(new JLabel("Profession:"), gbc);
        gbc.gridx = 1; add(professionDropdown, gbc); row++;
        // Inventory debug
        gbc.gridx = 0; gbc.gridy = row; gbc.gridwidth = 2;
        add(new JLabel("── Inventory ──"), gbc); row++;

        inventoryArea = new JTextArea(6, 20);
        inventoryArea.setEditable(false);
        inventoryArea.setFont(new Font("Monospaced", Font.PLAIN, 11));
        gbc.gridx = 0; gbc.gridy = row; gbc.gridwidth = 2;
        add(new JScrollPane(inventoryArea), gbc); row++;

        // Deliveries debug
        gbc.gridx = 0; gbc.gridy = row; gbc.gridwidth = 2;
        add(new JLabel("── Deliveries ──"), gbc); row++;

        deliveryArea = new JTextArea(4, 20);
        deliveryArea.setEditable(false);
        deliveryArea.setFont(new Font("Monospaced", Font.PLAIN, 11));
        gbc.gridx = 0; gbc.gridy = row; gbc.gridwidth = 2;
        add(new JScrollPane(deliveryArea), gbc);



        updateColonistStats();
    }

    /** The Utopian picked in the colonist dropdown, or null. */
    public Colonist getSelectedColonist() { return (Colonist) colonistDropdown.getSelectedItem(); }

    /** Run {@code action} whenever another Utopian is picked. */
    public void onSelectionChanged(Runnable action) { colonistDropdown.addActionListener(e -> action.run()); }

    public void updateColonistDropdown() {
        for (Colonist c : knownColonists)
            if (!c.isAlive()) colonistDropdown.removeItem(c);
        for (Colonist c : game.getColony().getColonists()) {
            if (!knownColonists.contains(c)) {
                colonistDropdown.addItem(c);
                knownColonists.add(c);
            }
        }
    }


    public void updateColonistStats() {
        updatingDropdown = true;
        Colonist selected = (Colonist) colonistDropdown.getSelectedItem();
        if (selected != null) {
            if (leadership.getCurrentLeader() == selected) {
                occupationLabel.setText("Tribe Leader");
                professionDropdown.setEnabled(false);
            } else {
                occupationLabel.setText(selected.getOccupation());
                professionDropdown.setEnabled(true);
                updatingProfessionDropdown = true;
                professionDropdown.setSelectedItem(selected.getProfession().getName());
                updatingProfessionDropdown = false;
            }
            energyLabel.setText(String.valueOf(selected.getEnergy()));
            hungerLabel.setText(selected.getHunger() + " (" + selected.getHungerLevel() + ")");
            hpLabel.setText(String.valueOf(selected.getHealth()));
            creditsLabel.setText(String.valueOf(selected.getWallet().getBalance()));
            ageLabel.setText(selected.getAge() + " Years " + selected.getAgeMonths() + " Months");
            colonistUpdate.setText(selected.getStatus());
            relPanel.updateTable(selected);
            statsPanel.showColonist(selected);
            // Inventory
            StringBuilder inv = new StringBuilder();
            if (selected.getInventory().isEmpty()) {
                inv.append("(empty)");
            } else {
                for (var stack : selected.getInventory().getStacks()) {
                    inv.append(stack.toString()).append("\n");
                }
            }
            inventoryArea.setText(inv.toString());

            // Deliveries
            StringBuilder del = new StringBuilder();
            if (!selected.getInventory().hasDeliveries()) {
                del.append("(none)");
            } else {
                for (var delivery : selected.getInventory().getDeliveries()) {
                    del.append("→ ").append(delivery.getDestination() != null ? "assigned" : "unassigned").append("\n");
                    for (var stack : delivery.getItems()) {
                        del.append("  ").append(stack.toString()).append("\n");
                    }
                }
            }
            deliveryArea.setText(del.toString());

            buildingLabel.setText(selected.getAssignedBuilding() != null
                    ? selected.getAssignedBuilding().getName() : "Unassigned");
            unassignButton.setEnabled(selected.getAssignedBuilding() != null);

            Dwelling home = selected.getDwelling();
            homeLabel.setText(home != null ? home.getName() : "Homeless");
            moveOutButton.setEnabled(home != null);
        }
        AssignMode mode = game.getAssignMode();
        assignButton.setText(mode.isPicking(selected, AssignMode.Target.WORKPLACE) ? "Cancel" : "Assign on map");
        moveInButton.setText(mode.isPicking(selected, AssignMode.Target.HOME) ? "Cancel" : "Move in on map");
        updatingDropdown = false;
    }

    /**
     * Enter assign mode for the selected Utopian (the next workplace or home clicked on the map),
     * or leave it if it's already picking that.
     */
    private void toggleAssignMode(AssignMode.Target target) {
        Colonist selected = getSelectedColonist();
        AssignMode mode = game.getAssignMode();
        if (selected == null || mode.isPicking(selected, target)) {
            mode.exit();
        } else {
            game.getBuildMode().exit(); // one map mode at a time
            mode.enter(selected, target);
        }
        updateColonistStats();
        repaintWindow();
    }

    /** Called by the map in assign mode: assign the assign-mode Utopian to {@code building}, then leave the mode. */
    public void assignFromMap(EmployingBuilding building) {
        Colonist colonist = game.getAssignMode().getColonist();
        game.getAssignMode().exit();
        if (colonist != null) assign(colonist, building);
        updateColonistStats();
        repaintWindow();
    }

    /** Called by the map in home assign mode: move the assign-mode Utopian into {@code home}, then leave the mode. */
    public void moveInFromMap(Dwelling home) {
        Colonist colonist = game.getAssignMode().getColonist();
        game.getAssignMode().exit();
        if (colonist != null && !home.addResident(colonist)) {
            JOptionPane.showMessageDialog(this, "Can't move " + colonist.getName() + " into " + home.getName()
                    + ": it's full.", "Error", JOptionPane.ERROR_MESSAGE);
        }
        updateColonistStats();
        repaintWindow();
    }

    /** The selected Utopian leaves their home. */
    private void moveOut() {
        Colonist selected = getSelectedColonist();
        if (selected != null) selected.moveOut();
        updateColonistStats();
    }

    /** Assign the selected Utopian to {@code building}; null unassigns. */
    private void assignTo(EmployingBuilding building) {
        Colonist selected = getSelectedColonist();
        if (selected != null) assign(selected, building);
        updateColonistStats();
    }

    private void assign(Colonist colonist, EmployingBuilding building) {
        if (!game.getColony().performAction(new AssignAction(colonist, building))) {
            JOptionPane.showMessageDialog(this, "Can't assign " + colonist.getName() + " to " + building.getName()
                    + ": wrong profession, no vacancy, or not enough credits for 24 hours of their pay.",
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    /** The map highlights assign-mode targets, so repaint it (the whole frame) when the mode changes. */
    private void repaintWindow() {
        Window w = SwingUtilities.getWindowAncestor(this);
        if (w != null) w.repaint();
    }

    private void changeColonistProfession() {
        Colonist selected = (Colonist) colonistDropdown.getSelectedItem();
        if (selected == null) return;
        if (leadership.getCurrentLeader() == selected) {
            JOptionPane.showMessageDialog(this, "The Tribe Leader's role cannot be changed!", "Leader Protected", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (selected.getAge() < 16) {
            JOptionPane.showMessageDialog(this, "Child Labour Laws bro", "Too young", JOptionPane.WARNING_MESSAGE);
            return;
        }
        String newProfessionName = (String) professionDropdown.getSelectedItem();
        if (newProfessionName == null || newProfessionName.equals(selected.getProfession().getName())) return;

        selected.setProfession(ProfessionRegistry.get(newProfessionName));
        if (selected.getAssignedBuilding() != null && !selected.getAssignedBuilding().canAssign(selected))
            selected.unassignBuilding();

        updateColonistStats();
    }



}
