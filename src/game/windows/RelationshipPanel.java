package game.windows;

import game.engine.colonist.Colonist;
import game.engine.Game;
import game.engine.relationships.Relationship;
import game.engine.relationships.RelationshipType;
import game.engine.time.GameTime;
import game.engine.time.TickListener;

import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;

public class RelationshipPanel extends JPanel implements TickListener {
    private JComboBox<Colonist> colonistDropdown;
    private JTable relationshipTable;
    private DefaultTableModel tableModel;
    private Game game;

    public RelationshipPanel(Game game) {
        this.game = game;
        setLayout(new BorderLayout(8,8));
        setPreferredSize(new Dimension(320, 0));

        String[] columns = {"Colonist", "Platonic", "Familial", "Romantic", "Sexual","Admiration","Proximity"};
        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        relationshipTable = new JTable(tableModel);
        relationshipTable.setFillsViewportHeight(true);
        relationshipTable.getColumnModel().getColumn(0).setPreferredWidth(200);
        add(new JScrollPane(relationshipTable), BorderLayout.CENTER);


    }

    public void updateTable(Colonist selectedcol) {
        tableModel.setRowCount(0);
        Colonist selected = selectedcol;
        if (selected == null) return;

        for (Relationship rel : selected.getRelationships().getAllRelationships()) {
            String otherName = rel.getOtherName();
            Object[] row = {
                    otherName + "("+rel.getType()+")",
                    rel.getValue(RelationshipType.PLATONIC),
                    rel.getValue(RelationshipType.FAMILIAL),
                    rel.getValue(RelationshipType.ROMANTIC),
                    rel.getValue(RelationshipType.SEXUAL),
                    rel.getValue(RelationshipType.ADMIRATION),
                    rel.getValue(RelationshipType.PROXIMITY)
            };
            tableModel.addRow(row);
        }
    }


    @Override
    public void onTick(GameTime time) {

    }
}
