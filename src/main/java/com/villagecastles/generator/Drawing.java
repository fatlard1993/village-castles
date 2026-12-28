package com.villagecastles.generator;

/**
 * Which hand drew a castle. A castle is drawn again from its seed for every chunk it crosses, so one half in the
 * ground when the drawings changed has to be finished by the hand that began it.
 */
public enum Drawing {
    /** Everything up to 1.1.11. Frozen: castles standing half-made in old worlds are finished from it. */
    FIRST,
    /** Wards, towers and rooms, cut by {@link com.villagecastles.generator.build.Mason}. */
    SECOND
}
