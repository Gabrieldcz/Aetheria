package com.aetheria.util;

/**
 * A boss the model gallery (character/BossGallery, front F18) can stop {@code tick} ticks into move {@code move} to be
 * photographed. While posed it does nothing else: no target, no blows, no reset of the move.
 */
public interface GalleryPose {
    void qaPose(int move,int tick);
}
