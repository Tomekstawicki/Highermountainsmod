package com.tomekstawicki.highermountains.worldgen.range;

/**
 * Cztery rodzaje gor. Numer (id) jest uzywany w funkcjach gestosci i do wyboru biomu.
 * Kolejnosc ma znaczenie: im wyzszy numer, tym wyzsze i rzadsze gory.
 */
public enum MountainType {
	LOW(1, "low_mountains"),
	MEDIUM(2, "medium_mountains"),
	HIGH(3, "high_mountains"),
	HIGHEST(4, "highest_mountains");

	private final int id;
	private final String biomeName;

	MountainType(int id, String biomeName) {
		this.id = id;
		this.biomeName = biomeName;
	}

	/** Numer 1-4 (0 oznacza "brak gor"). */
	public int id() {
		return id;
	}

	/** Nazwa biomu w przestrzeni nazw moda, np. "low_mountains". */
	public String biomeName() {
		return biomeName;
	}

	/** Zwraca rodzaj dla numeru 1-4 albo null dla 0 / blednej wartosci. */
	public static MountainType fromId(int id) {
		for (MountainType type : values()) {
			if (type.id == id) {
				return type;
			}
		}
		return null;
	}
}
