package game.windows;

import game.engine.Game;
import game.engine.time.GameClock;

import javax.swing.*;
import java.awt.*;

public class GameWindow {

    private final Game game;


    private final JLabel gameUpdate;
    private final JLabel creditsLabel;
    private final ColonistsWindow colonistWindow;
    private final JButton nextTurnBtn;

    private boolean autoRunning = false;
    private Timer autoTurnTimer;
    private final JButton autoRunButton;
    private final JToggleButton speedX2;
    private final JToggleButton speedX5;
    private MapPanel mapPanel;

    public GameWindow(Game game) {
        this.game = game;
        game.getClock().addTickListener((time) -> SwingUtilities.invokeLater(this::updateGameStats));

        JFrame frame = new JFrame("Utopia");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(1490, 550);
        frame.setLayout(new BorderLayout(10, 10));

        // ----- Top Panel -----
        JPanel infoPanel = new JPanel(new BorderLayout());
        JPanel statsRow = new JPanel();
        statsRow.setLayout(new BoxLayout(statsRow, BoxLayout.Y_AXIS));
        gameUpdate = new JLabel(game.getStatus(), SwingConstants.CENTER);
        gameUpdate.setAlignmentX(Component.CENTER_ALIGNMENT);
        statsRow.add(Box.createVerticalStrut(5));
        creditsLabel = new JLabel(" ", SwingConstants.CENTER);
        creditsLabel.setFont(new Font("Monospaced", Font.PLAIN, 14));
        creditsLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        statsRow.add(creditsLabel);
        statsRow.add(gameUpdate);
        statsRow.add(Box.createVerticalStrut(5));

        JComboBox<String> viewDropdown = new JComboBox<>(new String[]{"Map", "Relationships", "Advanced Stats", "Advanced Timeline", "Economy"});
        JPanel viewRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 5));
        viewRow.add(new JLabel("View:"));
        viewRow.add(viewDropdown);
        infoPanel.add(statsRow, BorderLayout.CENTER);
        infoPanel.add(viewRow,  BorderLayout.EAST);
        frame.add(infoPanel, BorderLayout.NORTH);

        // ----- Center Panel -----
        RelationshipPanel relPanel = new RelationshipPanel(game);
        game.getClock().addTickListener(relPanel);
        AdvancedStatsPanel statsPanel = new AdvancedStatsPanel(game);
        colonistWindow = new ColonistsWindow(game, relPanel, statsPanel);
        mapPanel = new MapPanel(game, this, game.getClock());

        JPanel cardPanel = new JPanel(new CardLayout());
        cardPanel.add(mapPanel, "Map");
        cardPanel.add(relPanel, "Relationships");
        cardPanel.add(statsPanel, "Advanced Stats");
        cardPanel.add(new TimelinePanel(game, colonistWindow, true), "Advanced Timeline");
        EconomyPanel economyPanel = new EconomyPanel(game);
        game.getClock().addTickListener(time -> SwingUtilities.invokeLater(economyPanel::refresh));
        cardPanel.add(economyPanel, "Economy");

        viewDropdown.addActionListener(e -> {
            CardLayout cl = (CardLayout) cardPanel.getLayout();
            cl.show(cardPanel, (String) viewDropdown.getSelectedItem());
        });

        JPanel centerPanel = new JPanel(new BorderLayout(10, 0));
        centerPanel.add(colonistWindow, BorderLayout.WEST);
        centerPanel.add(cardPanel,      BorderLayout.CENTER);
        centerPanel.add(new TimelinePanel(game, colonistWindow, false), BorderLayout.EAST);
        frame.add(centerPanel, BorderLayout.CENTER);

        // ----- Bottom Panel -----
        JPanel bottomPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 10));
        nextTurnBtn   = new JButton("End Turn");
        autoRunButton = new JButton("Auto Run");



        nextTurnBtn.addActionListener(e -> {
            game.getClock().tickOnce();
            updateGameStats();
        });
        autoRunButton.addActionListener(e -> toggleAutoRun());
        bottomPanel.add(nextTurnBtn);
        bottomPanel.add(autoRunButton);

        // Speed toggles: one at a time, each a multiple of the base tick rate; click again for x1
        speedX2 = new JToggleButton("x2");
        speedX5 = new JToggleButton("x5");
        speedX2.addActionListener(e -> {
            if (speedX2.isSelected()) speedX5.setSelected(false);
            applySpeed();
        });
        speedX5.addActionListener(e -> {
            if (speedX5.isSelected()) speedX2.setSelected(false);
            applySpeed();
        });
        bottomPanel.add(speedX2);
        bottomPanel.add(speedX5);
        frame.add(bottomPanel, BorderLayout.SOUTH);

        updateGameStats();
        frame.setVisible(true);
    }

    public ColonistsWindow getColonistWindow() { return colonistWindow; }

    public void repaintMap() { mapPanel.repaint(); }

    private void applySpeed() {
        int multiplier = speedX5.isSelected() ? 5 : speedX2.isSelected() ? 2 : 1;
        game.getClock().setSpeedMultiplier(multiplier);
    }

    private void toggleAutoRun() {
        GameClock clock = game.getClock();
        if (clock.isRunning()) {
            clock.stop();
            autoRunButton.setText("Auto Run");
        } else {
            clock.start();
            autoRunButton.setText("Stop");
        }
    }

    public void updateGameStats() {

        gameUpdate.setText(game.getStatus());
        creditsLabel.setText("Credits: " + game.getColony().getTreasury().getPlayerPool());
        colonistWindow.updateColonistDropdown();
        colonistWindow.updateColonistStats();
    }



    public static void startGame(Game game) { SwingUtilities.invokeLater(() -> new GameWindow(game)); }

    public void updateBuildModeIndicator() {
    }
}