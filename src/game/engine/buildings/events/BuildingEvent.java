package game.engine.buildings.events;

/**
 * Events on one building's own bus ({@code Building.events()}), for anyone who cares about that
 * building. Delivered synchronously on the firing thread, which may be a colonist's and may hold the
 * building's or its inventory's lock: keep handlers short, and have UI handlers only post to
 * {@code SwingUtilities.invokeLater}.
 */
public interface BuildingEvent {}
