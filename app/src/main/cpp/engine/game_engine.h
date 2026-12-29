#pragma once
// ============================================================
//  game_engine.h — محرك لعبة HarbElFarakh (C++ خالص)
//  ------------------------------------------------------------
//  هذا الهيدر لا يعرف شيئاً عن Android أو OpenGL أو JNI:
//  منطق اللعبة بالكامل (Game Loop systems / AI / Collisions /
//  Waves / Particles / Boss) يعيش هنا، ويمكن ترجمته واختباره
//  على أي منصة (انظر native-tests/host_test.cpp).
//
//  Single Source of Truth:
//  C++ يملك كل بيانات الكيانات وحالة اللعبة. طبقة Java لا
//  تحتفظ بأي نسخة منها. الرسم (renderer.cpp) يقرأ هذا المحرك
//  من نفس خيط التحديث، فلا توجد أي مزامنة أو نسخ حالة.
//
//  حدود الخيوط (Threading contract):
//  - update() والرسم يعملان على خيط Native واحد (في native_bridge).
//  - enqueueTouch()/enqueueCommand() آمنتان من أي خيط (قائمة محمية بقفل).
//  - score/wave/state مكشوفة كـ atomics لقراءتها من JNI عند الحاجة.
// ============================================================
#include <array>
#include <atomic>
#include <cmath>
#include <cstdint>
#include <deque>
#include <mutex>
#include <random>
#include <string>
#include <vector>

namespace harb {

// ---------- أنواع أساسية (ترتيب القيم = عقد JNI مع Java، لا تغيّره) ----------
enum class GameState { Menu = 0, Playing = 1, Paused = 2, GameOver = 3, MissionComplete = 4 };

enum class GameEventType {
    Shoot = 0, ChickHit = 1, ChickDie = 2, Explosion = 3, PlayerHit = 4,
    PlayerDie = 5, PowerUp = 6, MissileLaunch = 7, WaveStart = 8,
    BossWarn = 9, BossDie = 10, WaveClear = 11, ShieldBlock = 12,
    GameOver = 13, Click = 14, EggLob = 15, MissionComplete = 16
};

enum class Command {
    StartGame = 0, Restart = 1, Pause = 2, Resume = 3,
    TogglePause = 4, LaunchMissile = 5, ToMenu = 6
};

enum class ChickenType { Row, Vee, Dive, Ellipse, Boss };
enum class PowerKind { Weapon = 0, Shield = 1, Missile = 2, Life = 3 };

// ---------- رياضيات بسيطة ثنائية الأبعاد ----------
struct Vec2 {
    float x = 0.f, y = 0.f;
    Vec2 operator+(const Vec2& o) const { return {x + o.x, y + o.y}; }
    Vec2 operator-(const Vec2& o) const { return {x - o.x, y - o.y}; }
    Vec2 operator*(float s) const { return {x * s, y * s}; }
};
inline float lengthSq(const Vec2& v) { return v.x * v.x + v.y * v.y; }
inline float length(const Vec2& v) { return std::sqrt(lengthSq(v)); }

// ---------- الكيانات (تُملك وتُحدّث في المحرك فقط) ----------
struct Bullet { Vec2 pos; Vec2 vel; float radius = 5.f; bool alive = true; };
struct Egg {
    Vec2 pos; Vec2 vel; float radius = 11.f;
    float rot = 0.f, vr = 0.f; bool alive = true;
};
struct Missile {
    Vec2 pos; Vec2 vel; float radius = 8.f; int dmg = 3;
    unsigned long long targetId = 0; float trail = 0.f; bool alive = true;
};
struct PowerUp { Vec2 pos; PowerKind kind; float phase = 0.f; bool alive = true; };

struct Particle {
    Vec2 pos; Vec2 vel;
    float rot = 0.f, vr = 0.f, size = 8.f;
    float life = 1.f, maxLife = 1.f;
    int kind = 0; // 0 = ريشة، 1 = شرارة، 2 = دخان/أثر صاروخ
    std::array<float, 4> color{1.f, 1.f, 1.f, 1.f};
    bool alive = true;
};

struct FloatingText {
    Vec2 pos;
    std::string text;
    float size = 20.f;
    std::array<float, 4> color{1.f, 1.f, 1.f, 1.f};
    float life = 1.f, maxLife = 1.f;
};

struct Banner {
    std::string text;
    std::string sub;
    float timer = 0.f;
};

struct Event { GameEventType type; float x = 0.f, y = 0.f; int value = 0; };

struct Chicken {
    unsigned long long id = 0;
    Vec2 pos;
    Vec2 base;   // مركز التشكيلة
    int hp = 3, maxHp = 3;
    ChickenType type = ChickenType::Row;
    float phase = 0.f;      // إزاحة طور الحركة
    float fireTimer = 2.f;  // عدّاد قذف البيض
    float scale = 1.f;      // الأم العملاقة = 3.1
    float hitFlash = 0.f;
    // ذكاء الانقضاض (Dive)
    int diveMode = 0;       // 0 = انتظار، 1 = انقضاض، 2 = عودة
    float diveTimer = 0.f;
    Vec2 diveVel{0.f, 300.f};
    // ذكاء الزعيم
    float summonTimer = 6.f, barrageTimer = 2.2f;
    bool alive = true;
};

struct Player {
    Vec2 pos;
    float radius = 24.f;
    int lives = 3;
    int weaponLevel = 0;    // 0..5
    int shield = 0;
    int missiles = 2;
    float fireCooldown = 0.f;
    float missileCooldown = 0.f;
    float invulnTimer = 0.f;
    float tilt = 0.f;
};

// ============================================================
class GameEngine {
public:
    // أبعاد العالم المنطقي الثابتة — كل المنطق والرسم يعملان بهذه الوحدات
    static constexpr float kWorldW = 960.f;
    static constexpr float kWorldH = 640.f;

    // بنية المهمات (نمط Chicken Invaders): مهمات متسلسلة، كل منها موجات تنتهي بزعيم
    static constexpr int kMissionCount = 10;
    static constexpr int kWavesPerMission = 5; // الموجة الأخيرة في كل مهمة = الزعيم

    GameEngine();

    void init();                                    // حالة القائمة (وضع جذب Attract)
    void seedRandom(uint32_t seed);                 // إعادة بذر مولّد العشوائية (إنتاج/اختبار)
    void setMission(int index);                     // اختيار مهمة من القائمة (يُطبَّق عند بدء اللعب التالي)
    static const char* missionName(int index);      // اسم المهمة الإنجليزي للبانرات داخل اللعبة
    void resizeSurface(int wPx, int hPx);           // تحويل اللمس/العرض (Letterbox Fit)

    // إدخال آمن من أي خيط — تُستهلك في بداية update() على خيط المحرك
    void enqueueTouchPx(float xPx, float yPx, bool down);
    void enqueueCommand(Command cmd);

    void update(float dt);                          // خطوة محاكاة واحدة (dt صغير ثابت)

    // أحداث مولّدة في هذه الخطوة — يستهلكها الجسر بعد كل تحديث
    std::vector<Event> drainEvents();

    // ---- وصول للرسم (نفس الخيط) ----
    GameState state() const { return state_; }
    float time() const { return time_; }
    float shake() const { return shake_; }
    const Player& player() const { return player_; }
    const std::vector<Chicken>& chickens() const { return chickens_; }
    const std::vector<Bullet>& bullets() const { return bullets_; }
    const std::vector<Egg>& eggs() const { return eggs_; }
    const std::vector<Missile>& missiles() const { return missiles_; }
    const std::vector<PowerUp>& powerups() const { return powerUps_; }
    const std::vector<Particle>& particles() const { return particles_; }
    const std::vector<FloatingText>& texts() const { return texts_; }
    const Banner& banner() const { return banner_; }
    const Chicken* findBoss() const;
    int combo() const { return combo_; }
    int coins() const { return coins_; }
    int kills() const { return kills_; }

    // ---- تحويل المنطقي <-> سطح العرض (يستخدمه الرسام واللمس) ----
    float viewScale() const { return viewScale_; }
    float viewOffX() const { return viewOffX_; }
    float viewOffY() const { return viewOffY_; }
    int surfaceW() const { return surfaceW_; }
    int surfaceH() const { return surfaceH_; }

    // ---- قيم آمنة القراءة من أي خيط (JNI getters) ----
    int score() const { return score_.load(); }
    int wave() const { return wave_.load(); }
    int stateCode() const { return stateCode_.load(); }
    int missionIndex() const { return mission_.load(); }
    int galaxy() const { return galaxy_.load(); }
    int lives() const { return lives_.load(); }

private:
    struct InputItem {
        enum Kind { Touch, CommandKind } kind;
        float x = 0.f, y = 0.f;
        bool down = false;
        Command cmd = Command::StartGame;
    };

    void setState(GameState s);
    void drainInputs();
    void applyCommand(Command cmd);
    void resetRun();
    void startWave(int n, bool attractMode);
    void startMission(int index, bool attractMode, bool restoreSnapshot);
    void completeMission();
    int scalingWave() const; // رقم موجة عالمي للصعوبة عبر المهمات والمجرات

    void spawnChicken(Vec2 pos, int hp, ChickenType type, float scale = 1.f);
    void moveChickens(float dt);
    void updateChickenWeapons(float dt);
    void fireWeapons();
    void launchMissiles();
    void layEgg(const Chicken& c, bool aimed, float speedMult = 1.f);

    void damageChicken(Chicken& c, int dmg);
    void killChicken(Chicken& c, bool awardScore);
    void hitPlayer();
    void dropPowerUp(Vec2 pos);
    void applyPowerUp(PowerKind kind);

    void burstFeathers(Vec2 pos, int count, bool boss);
    void burstSparks(Vec2 pos, int count, const std::array<float, 4>& color);
    void explosionAt(Vec2 pos, bool big);
    void addText(Vec2 pos, const std::string& text,
                 const std::array<float, 4>& color, float size);
    void showBanner(const std::string& text, const std::string& sub);
    void pushEvent(GameEventType t, float x = 0.f, float y = 0.f, int value = 0);

    bool circleHit(Vec2 a, float ra, Vec2 b, float rb) const {
        const float rr = ra + rb;
        return lengthSq(a - b) < rr * rr;
    }
    float randf(float lo, float hi) {
        std::uniform_real_distribution<float> d(lo, hi);
        return d(rng_);
    }

    GameState state_ = GameState::Menu;
    Player player_;
    std::vector<Chicken> chickens_;
    std::vector<Bullet> bullets_;
    std::vector<Egg> eggs_;
    std::vector<Missile> missiles_;
    std::vector<PowerUp> powerUps_;
    std::vector<Particle> particles_;
    std::vector<FloatingText> texts_;
    std::vector<Event> events_;
    Banner banner_;

    float time_ = 0.f;
    float shake_ = 0.f;
    int combo_ = 0;
    float comboTimer_ = 0.f;
    int coins_ = 0;
    int kills_ = 0;
    bool pendingNextWave_ = false;
    float waveDelay_ = 0.f;

    unsigned long long nextId_ = 1;

    // سطح العرض وتحويل الإحداثيات
    int surfaceW_ = 0, surfaceH_ = 0;
    float viewScale_ = 1.f, viewOffX_ = 0.f, viewOffY_ = 0.f;

    // إدخال (من خيوط أخرى)
    std::mutex inputMutex_;
    std::deque<InputItem> inputQueue_;
    Vec2 touchTarget_{};
    bool touchActive_ = false;

    // قيم مقروءة عبر JNI من أي خيط
    std::atomic<int> score_{0};
    std::atomic<int> wave_{1};
    std::atomic<int> stateCode_{0};
    std::atomic<int> mission_{0};
    std::atomic<int> galaxy_{1};
    std::atomic<int> lives_{3};
    std::atomic<int> selectedMission_{0};
    int scoreAtMissionStart_ = 0, coinsAtMissionStart_ = 0;
    int weaponAtMissionStart_ = 0, missilesAtMissionStart_ = 2;

    std::mt19937 rng_{1234567u}; // بذرة ثابتة لقابلية إعادة الاختبارات
};

} // namespace harb
