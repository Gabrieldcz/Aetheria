package com.aetheria.city;
public record CityRegion(String id,String name,String subtitle,int x,int y,int z,int radius,boolean built) {
    public boolean blocksSpawn(boolean natural,boolean hostile,double px,double py,double pz) { return natural && hostile && contains(px,py,pz); }
    public boolean contains(double px,double py,double pz) {
        return px>=x-radius && px<=x+radius+1 && pz>=z-radius && pz<=z+radius+1 && py>=y-8 && py<=y+40;
    }
}
