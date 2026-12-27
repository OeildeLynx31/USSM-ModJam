package com.ussm.the_undervoid.technique;

import com.ussm.the_undervoid.technique.custom.Ascension;
import com.ussm.the_undervoid.technique.custom.BladeFan;
import com.ussm.the_undervoid.technique.custom.BladeStorm;
import com.ussm.the_undervoid.technique.custom.EarthStrike;
import com.ussm.the_undervoid.technique.custom.Iaido;
import com.ussm.the_undervoid.technique.custom.MirrorClones;
import com.ussm.the_undervoid.technique.custom.PlantedBlade;
import com.ussm.the_undervoid.technique.custom.Veil;
import com.ussm.the_undervoid.technique.custom.VoidSlash;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

public class Techniques {
    private static final Map<String, Technique> ALL = new LinkedHashMap<>();

    public static final Technique EARTH_STRIKE = add(new EarthStrike());
    public static final Technique BLADE_FAN = add(new BladeFan());
    public static final Technique BLADE_STORM = add(new BladeStorm());
    public static final Technique MIRROR_CLONES = add(new MirrorClones());
    public static final Technique VEIL = add(new Veil());
    public static final Technique VOID_SLASH = add(new VoidSlash());
    public static final Technique IAIDO = add(new Iaido());
    public static final Technique ASCENSION = add(new Ascension());
    public static final Technique PLANTED_BLADE = add(new PlantedBlade());

    private static Technique add(Technique technique) {
        ALL.put(technique.id(), technique);
        return technique;
    }

    public static Technique get(String id) {
        return ALL.get(id);
    }

    public static Collection<Technique> all() {
        return ALL.values();
    }
}
