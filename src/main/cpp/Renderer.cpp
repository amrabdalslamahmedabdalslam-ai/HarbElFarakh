// Native Renderer utilities for the hybrid Java-C++ architecture.
// Provides mathematical functions and effect computations that Java
// can use for drawing and game logic, while the actual Android Canvas
// rendering remains in GameView.java for compatibility and simplicity.

#include <cmath>
#include <algorithm>

// Compute a simple exponential fade factor for VFX
// Returns factor in range [0, 1] based on life ratio
float computeFadeFactor(float life, float maxLife) {
    if (maxLife <= 0.f) return 0.f;
    if (life <= 0.f) return 0.f;
    if (life >= maxLife) return 1.f;
    return life / maxLife;
}

// Compute gravitational acceleration vector
// ay is positive downward (Android coordinate system)
void computeGravityAcceleration(float& ax, float& ay, float gravity) {
    ax = 0.f;
    ay = gravity; // e.g., 300.f pixels/s²
}

// Compute a point on a circle given center, radius, and angle
// Angle in radians; Android: 0 radians is right, PI/2 is down
void computeCirclePosition(float cx, float cy, float radius, float angle,
                          float& ox, float& oy) {
    ox = cx + radius * std::cos(angle);
    oy = cy + radius * std::sin(angle);
}

// Linear interpolation between two values
// Commonly used for animated values (opacity, position, etc.)
float lerp(float a, float b, float t) {
    // Clamp t to [0, 1] range
    if (t <= 0.f) return a;
    if (t >= 1.f) return b;
    return a + (b - a) * t;
}

// Compute color interpolation with alpha blending
// Returns ARGB color with interpolated components
unsigned int interpolateColor(unsigned int color1, unsigned int color2, float progress) {
    // Clamp progress
    if (progress <= 0.f) return color1;
    if (progress >= 1.f) return color2;

    // Extract RGBA components (assuming 0xAARRGGBB format)
    unsigned char r1 = (color1 >> 16) & 0xFF;
    unsigned char g1 = (color1 >> 8) & 0xFF;
    unsigned char b1 = color1 & 0xFF;
    unsigned char a1 = (color1 >> 24) & 0xFF;

    unsigned char r2 = (color2 >> 16) & 0xFF;
    unsigned char g2 = (color2 >> 8) & 0xFF;
    unsigned char b2 = color2 & 0xFF;
    unsigned char a2 = (color2 >> 24) & 0xFF;

    // Interpolate each component
    unsigned char r = static_cast<unsigned char>(r1 + (r2 - r1) * progress);
    unsigned char g = static_cast<unsigned char>(g1 + (g2 - g1) * progress);
    unsigned char b = static_cast<unsigned char>(b1 + (b2 - b1) * progress);
    unsigned char a = static_cast<unsigned char>(a1 + (a2 - a1) * progress);

    // Return as 0xAARRGGBB
    return (a << 24) | (r << 16) | (g << 8) | b;
}

// Compute exponential decay factor
// Returns remaining factor after 'time' seconds with 'decay' rate
float computeDecayFactor(float initial, float decay, float time) {
    if (time <= 0.f) return initial;
    if (decay <= 0.f) return initial;
    return initial * std::exp(-decay * time);
}

// Compute circular orbit position around a center point
// Useful for enemy patterns, satellite orbits, etc.
void computeOrbitPosition(float cx, float cy, float radius, float angle,
                          float& ox, float& oy) {
    ox = cx + radius * std::cos(angle);
    oy = cy + radius * std::sin(angle);
}

// Compute velocity for explosion particle given center and angle
void computeExplosionParticleVelocity(float centerX, float centerY,
                                     float angle, float speed,
                                     float& vx, float& vy) {
    vx = speed * std::cos(angle);
    vy = speed * std::sin(angle);
}

// Compute screen-shake decay magnitude
// initial: initial shake magnitude
// decay: decay rate per second
// elapsed: time elapsed in seconds
float computeScreenShake(float initial, float decay, float elapsed) {
    if (elapsed <= 0.f) return initial;
    return initial * std::exp(-decay * elapsed);
}

// Wrap an angle to [-PI, PI] range
// Useful for normalizing rotation angles
float wrapAngle(float angle) {
    const float PI = 3.14159265359f;
    float result = std::fmod(angle, 2.f * PI);
    if (result > PI) result -= 2.f * PI;
    if (result < -PI) result += 2.f * PI;
    return result;
}

// Compute distance between two points
float computeDistance(float x1, float y1, float x2, float y2) {
    float dx = x2 - x1;
    float dy = y2 - y1;
    return std::sqrt(dx * dx + dy * dy);
}

// Compute squared distance (avoids sqrt when not needed)
float computeSquaredDistance(float x1, float y1, float x2, float y2) {
    float dx = x2 - x1;
    float dy = y2 - y1;
    return dx * dx + dy * dy;
}

// Normalize a value to [0, 1] range between min and max
// Returns 0 if value <= min, 1 if value >= max
float normalize(float value, float minVal, float maxVal) {
    if (maxVal <= minVal) return 0.f;
    if (value <= minVal) return 0.f;
    if (value >= maxVal) return 1.f;
    return (value - minVal) / (maxVal - minVal);
}

// Angle difference: shortest rotation from angle1 to angle2
// Result in [-PI, PI]
float angleDifference(float angle1, float angle2) {
    float diff = angle2 - angle1;
    const float PI = 3.14159265359f;
    // Normalize to [-PI, PI]
    while (diff > PI) diff -= 2.f * PI;
    while (diff < -PI) diff += 2.f * PI;
    return diff;
}

// Smoothstep function: smooth Hermite interpolation
// t is clamped to [0, 1], result is smoothed
float smoothstep(float edge0, float edge1, float x) {
    // Clamp x to [edge0, edge1]
    if (x <= edge0) return 0.f;
    if (x >= edge1) return 1.f;
    x = (x - edge0) / (edge1 - edge0);
    // Hermite interpolation
    return x * x * (3.f - 2.f * x);
}
