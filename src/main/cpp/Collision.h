#ifndef COLLISION_H
#define COLLISION_H

// Axis-aligned bounding box check for rectangles.
bool aabb(float ax, float ay, float aw, float ah,
          float bx, float by, float bw, float bh);

// Circle‑circle collision.
bool circleCollision(float ax, float ay, float ar,
                     float bx, float by, float br);

// Bullet‑chicken collision (simple radius check).
bool bulletHitChicken(float bx, float by, float br,
                      float cx, float cy, float cr);

// Player‑chicken collision.
bool playerHitChicken(float px, float py, float pr,
                      float cx, float cy, float cr);

#endif // COLLISION_H