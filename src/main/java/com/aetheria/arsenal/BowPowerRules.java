package com.aetheria.arsenal;

public final class BowPowerRules {
    public static boolean allowed(String originDimension,String impactDimension,String ownerDimension,double distanceSquared,double range){
        return originDimension.equals(impactDimension)&&originDimension.equals(ownerDimension)&&Double.isFinite(distanceSquared)&&Double.isFinite(range)&&distanceSquared>=0&&range>0&&distanceSquared<=range*range;
    }
    private BowPowerRules() { }
}
