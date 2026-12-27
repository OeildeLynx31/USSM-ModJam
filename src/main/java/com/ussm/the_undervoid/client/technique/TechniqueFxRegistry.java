package com.ussm.the_undervoid.client.technique;

import com.ussm.the_undervoid.client.technique.fx.AscensionFx;
import com.ussm.the_undervoid.client.technique.fx.BladeFanFx;
import com.ussm.the_undervoid.client.technique.fx.BladeStormFx;
import com.ussm.the_undervoid.client.technique.fx.EarthStrikeFx;
import com.ussm.the_undervoid.client.technique.fx.IaidoFx;
import com.ussm.the_undervoid.client.technique.fx.MirrorClonesFx;
import com.ussm.the_undervoid.client.technique.fx.PlantedBladeFx;
import com.ussm.the_undervoid.client.technique.fx.VeilFx;
import com.ussm.the_undervoid.client.technique.fx.VoidSlashFx;

import java.util.HashMap;
import java.util.Map;

public class TechniqueFxRegistry {
    static final Map<String, TechniqueFx> FX = new HashMap<>();

    static {
        FX.put("earth_strike", new EarthStrikeFx());
        FX.put("blade_fan", new BladeFanFx());
        FX.put("blade_storm", new BladeStormFx());
        FX.put("mirror_clones", new MirrorClonesFx());
        FX.put("veil", new VeilFx());
        FX.put("void_slash", new VoidSlashFx());
        FX.put("iaido", new IaidoFx());
        FX.put("ascension", new AscensionFx());
        FX.put("planted_blade", new PlantedBladeFx());
    }

    public static TechniqueFx get(String id) {
        return FX.get(id);
    }
}
