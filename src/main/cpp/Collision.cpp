#include "Collision.h"
#include <cmath>

bool aabb(float ax, float ay, float aw, float ah,
          float bx, float by, float bw, float bh) {
    return (ax < bw + bx && aw + ax > bx &&
            ay < by + bh && ah + ay > by);
}

bool circleCollision(float ax, float ay, float ar,
                     float bx, float by, float br) {
    float dx = ax - bx;
    float dy = ay - by;
    float distSq = dx * dx + dy * dy;
    float radSum = ar + br;
    return distSq <= radSum * radSum;
}

bool bulletHitChicken(float bx, float by, float br,
                      float cx, float cy, float cr) {
    return circleCollision(bx, by, br, cx, cy, cr);
}

bool playerHitChicken(float px, float py, float pr,
                      float cx, float cy, float cr) {
    return circleCollision(px, py, pr, cx, cy, cr);
}