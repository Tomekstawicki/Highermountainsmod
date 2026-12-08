package com.tomekstawicki.highermountains.worldgen.range;

/**
 * Wynik zapytania o jedna kolumne swiata (x, z).
 *
 * @param type  rodzaj gor w tym miejscu albo null, jesli to zwykly teren
 * @param t     jak gleboko wewnatrz pasma lezy punkt: 0 na krawedzi, 1 w centrum
 * @param lift  o ile blokow podniesc teren Vanilla (0 poza pasmem)
 * @param rangeId unikalny numer pasma (0 jesli brak); przydatny w testach
 */
public record RangeSample(MountainType type, double t, double lift, long rangeId) {

	public static final RangeSample NONE = new RangeSample(null, 0, 0, 0);

	public boolean inRange() {
		return type != null;
	}

	/** Numer rodzaju 0-4, wygodny do zapisu w funkcji gestosci. */
	public int typeId() {
		return type == null ? 0 : type.id();
	}
}
