// ============================================================
//  game_engine.cpp — منطق لعبة HarbElFarakh بالكامل (C++ خالص)
//  الأنظمة: GameState / Waves / Chicken AI (4 تشكيلات + Boss) /
//  Bullets / Eggs / Missiles / PowerUps / Collisions /
//  Particles / Score+Combo / FloatingTexts / Events للصوت والواجهة.
//  لا Android ولا OpenGL هنا — الرسم يقرأ هذه الحالة كما هي.
// ============================================================
#include "game_engine.h"

#include <algorithm>
#include <utility>

namespace harb {
namespace {

constexpr std::array<float, 4> kWhite{1.f, 1.f, 1.f, 1.f};
constexpr std::array<float, 4> kGold{1.f, 0.85f, 0.25f, 1.f};
constexpr std::array<float, 4> kRed{1.f, 0.32f, 0.32f, 1.f};
constexpr std::array<float, 4> kCyan{0.35f, 0.80f, 1.f, 1.f};
constexpr std::array<float, 4> kOrange{1.f, 0.62f, 0.25f, 1.f};
constexpr std::array<float, 4> kPink{1.f, 0.45f, 0.65f, 1.f};

bool finiteVec(Vec2 v) {
    return std::isfinite(v.x) && std::isfinite(v.y);
}

} // namespace

GameEngine::GameEngine() = default;

// ------------------------- التهيئة والحالة -------------------------
void GameEngine::init() {
    resetRun();
    setState(GameState::Menu);
    startWave(1, /*attractMode=*/true);
}

void GameEngine::seedRandom(uint32_t seed) {
    rng_.seed(seed);
}

void GameEngine::setState(GameState s) {
    state_ = s;
    stateCode_.store(static_cast<int>(s));
}

void GameEngine::resetRun() {
    player_ = Player{};
    player_.pos = {kWorldW * 0.5f, kWorldH - 70.f};
    touchTarget_ = player_.pos;
    touchActive_ = false;

    chickens_.clear();
    bullets_.clear();
    eggs_.clear();
    missiles_.clear();
    powerUps_.clear();
    particles_.clear();
    texts_.clear();
    events_.clear();

    score_.store(0);
    wave_.store(1);
    galaxy_.store(1);
    lives_.store(3);
    combo_ = 0;
    comboTimer_ = 0.f;
    coins_ = 0;
    kills_ = 0;
    pendingNextWave_ = false;
    waveDelay_ = 0.f;
    shake_ = 0.f;
    banner_.timer = 0.f;
}

// ------------------------- السطح والإدخال -------------------------
void GameEngine::resizeSurface(int wPx, int hPx) {
    if (wPx <= 0 || hPx <= 0) return;
    surfaceW_ = wPx;
    surfaceH_ = hPx;
    viewScale_ = std::min(wPx / kWorldW, hPx / kWorldH);
    viewOffX_ = (wPx - kWorldW * viewScale_) * 0.5f;
    viewOffY_ = (hPx - kWorldH * viewScale_) * 0.5f;
}

void GameEngine::enqueueTouchPx(float xPx, float yPx, bool down) {
    if (!std::isfinite(xPx) || !std::isfinite(yPx)) return;
    std::lock_guard<std::mutex> lock(inputMutex_);
    InputItem item;
    item.kind = InputItem::Touch;
    item.x = xPx;
    item.y = yPx;
    item.down = down;
    inputQueue_.push_back(item);
}

void GameEngine::enqueueCommand(Command cmd) {
    std::lock_guard<std::mutex> lock(inputMutex_);
    InputItem item;
    item.kind = InputItem::CommandKind;
    item.cmd = cmd;
    inputQueue_.push_back(item);
}

void GameEngine::drainInputs() {
    std::deque<InputItem> local;
    {
        std::lock_guard<std::mutex> lock(inputMutex_);
        local.swap(inputQueue_);
    }
    for (const auto& item : local) {
        if (item.kind == InputItem::Touch) {
            if (surfaceW_ > 0 && viewScale_ > 0.f) {
                touchTarget_.x = (item.x - viewOffX_) / viewScale_;
                touchTarget_.y = (item.y - viewOffY_) / viewScale_;
            } else {
                touchTarget_.x = item.x; // قبل أول resize: افترض إحداثيات منطقية
                touchTarget_.y = item.y;
            }
            touchTarget_.x = std::clamp(touchTarget_.x, 0.f, kWorldW);
            touchTarget_.y = std::clamp(touchTarget_.y, 0.f, kWorldH);
            touchActive_ = item.down;
            if (!finiteVec(touchTarget_)) touchActive_ = false;
        } else {
            applyCommand(item.cmd);
        }
    }
}

void GameEngine::applyCommand(Command cmd) {
    switch (cmd) {
        case Command::StartGame:
            if (state_ == GameState::Playing || state_ == GameState::Paused) break;
            startMission(selectedMission_.load(), false, /*restoreSnapshot=*/false);
            setState(GameState::Playing);
            break;
        case Command::Restart:
            if (state_ == GameState::Menu) break;
            startMission(mission_.load(), false, /*restoreSnapshot=*/true);
            setState(GameState::Playing);
            break;
        case Command::Pause:
            if (state_ == GameState::Playing) setState(GameState::Paused);
            break;
        case Command::Resume:
            if (state_ == GameState::Paused) setState(GameState::Playing);
            break;
        case Command::TogglePause:
            if (state_ == GameState::Playing) setState(GameState::Paused);
            else if (state_ == GameState::Paused) setState(GameState::Playing);
            break;
        case Command::LaunchMissile:
            if (state_ == GameState::Playing) launchMissiles();
            break;
        case Command::ToMenu:
            resetRun();
            mission_.store(selectedMission_.load());
            setState(GameState::Menu);
            startWave(1, true);
            break;
    }
}

// ------------------------- المهمات -------------------------
void GameEngine::setMission(int index) {
    if (index < 0 || index >= kMissionCount) return;
    selectedMission_.store(index);
}

const char* GameEngine::missionName(int index) {
    // عقد عرض فقط: المقابل العربي في Java (MainActivity.MISSION_NAMES_AR) بنفس الترتيب
    static const char* const kNames[kMissionCount] = {
        "FIRST FLIGHT", "VEE ATTACK", "DIVE SQUADRON", "ORBIT CHAOS",
        "EGG BARRAGE", "FURY OF THE HEN", "NIGHT SWARM", "IRON BEAKS",
        "STAR STORM", "GALAXY GUARDIAN"
    };
    if (index < 0 || index >= kMissionCount) return "MISSION";
    return kNames[index];
}

int GameEngine::scalingWave() const {
    return ((galaxy_.load() - 1) * kMissionCount + mission_.load()) * kWavesPerMission +
           wave_.load();
}

void GameEngine::startMission(int index, bool attractMode, bool restoreSnapshot) {
    if (index < 0 || index >= kMissionCount) index = 0;
    if (restoreSnapshot) {
        // إعادة محاولة المهمة: استعادة لقطة بداية المهمة كما سُلّمت أول مرة
        score_.store(scoreAtMissionStart_);
        coins_ = coinsAtMissionStart_;
        player_.weaponLevel = weaponAtMissionStart_;
        player_.missiles = missilesAtMissionStart_;
    }
    mission_.store(index);

    // تجهيز اللاعب للمهمة: أرواح ودرع جديدان؛ السلاح والصواريخ يُحملان بين المهمات
    player_.lives = 3;
    lives_.store(3);
    player_.shield = 0;
    player_.invulnTimer = 0.f;
    player_.fireCooldown = 0.f;
    player_.missileCooldown = 0.f;
    player_.pos = {kWorldW * 0.5f, kWorldH - 70.f};
    touchTarget_ = player_.pos;
    touchActive_ = false;

    chickens_.clear();
    bullets_.clear();
    eggs_.clear();
    missiles_.clear();
    powerUps_.clear();
    combo_ = 0;
    comboTimer_ = 0.f;
    pendingNextWave_ = false;
    waveDelay_ = 0.f;

    scoreAtMissionStart_ = score_.load();
    coinsAtMissionStart_ = coins_;
    weaponAtMissionStart_ = player_.weaponLevel;
    missilesAtMissionStart_ = player_.missiles;

    startWave(1, attractMode);
}

void GameEngine::completeMission() {
    const int m = mission_.load();
    score_.fetch_add(1000 + m * 250);
    coins_ += 25 + m * 5;
    eggs_.clear();
    bullets_.clear();
    missiles_.clear();
    showBanner("MISSION CLEAR!", missionName(m));
    pushEvent(GameEventType::MissionComplete, 0.f, 0.f, m);
    // تجهيز الاختيار التالي: المهمة اللاحقة، أو مجرة جديدة أصعب بعد الأخيرة
    if (m + 1 < kMissionCount) {
        selectedMission_.store(m + 1);
    } else {
        selectedMission_.store(0);
        galaxy_.fetch_add(1);
    }
    setState(GameState::MissionComplete);
}

// ------------------------- الموجات -------------------------
void GameEngine::spawnChicken(Vec2 pos, int hp, ChickenType type, float scale) {
    Chicken c;
    c.id = nextId_++;
    c.pos = pos;
    c.base = pos;
    c.hp = c.maxHp = hp;
    c.type = type;
    c.scale = scale;
    c.phase = randf(0.f, 6.2831f);
    c.fireTimer = randf(1.2f, 3.2f);
    c.diveTimer = randf(1.6f, 4.2f);
    chickens_.push_back(c);
}

void GameEngine::startWave(int n, bool attractMode) {
    wave_.store(n);
    chickens_.clear();
    eggs_.clear();
    bullets_.clear();
    missiles_.clear();
    pendingNextWave_ = false;
    waveDelay_ = 0.f;

    const int sw = scalingWave(); // صعوبة عالمية عبر المهمات/المجرات
    const int hpBonus = (sw - 1) / 4;

    if (n >= kWavesPerMission) {
        // ===== الزعيم =====
        spawnChicken({kWorldW * 0.5f, 132.f}, 110 + sw * 16, ChickenType::Boss, 3.1f);
        if (!attractMode) {
            showBanner("WARNING", "MOTHER HEN APPROACHES");
            pushEvent(GameEventType::BossWarn);
        }
        return;
    }

    const char* formationName = "";
    switch ((sw - 1) % 4) {
        case 0: { // صف أفقي
            formationName = "ROW FORMATION";
            const int count = std::min(8 + sw / 2, 12);
            const float gap = std::min(880.f / float(count), 100.f);
            const float x0 = kWorldW * 0.5f - (count - 1) * gap * 0.5f;
            for (int i = 0; i < count; ++i) {
                spawnChicken({x0 + i * gap, 95.f + (i % 2) * 26.f},
                             3 + hpBonus, ChickenType::Row);
            }
            break;
        }
        case 1: { // تشكيلة V
            formationName = "V FORMATION";
            const int count = 11;
            for (int i = 0; i < count; ++i) {
                const int off = std::abs(i - (count - 1) / 2);
                spawnChicken({kWorldW * 0.5f + (i - (count - 1) / 2) * 72.f,
                              190.f - off * 34.f},
                             3 + hpBonus, ChickenType::Vee);
            }
            break;
        }
        case 2: { // أعمدة غوّاصة
            formationName = "DIVE COLUMNS";
            for (int i = 0; i < 5; ++i) {
                spawnChicken({kWorldW * 0.28f, 90.f + i * 52.f}, 4 + hpBonus, ChickenType::Dive);
                spawnChicken({kWorldW * 0.72f, 90.f + i * 52.f}, 4 + hpBonus, ChickenType::Dive);
            }
            break;
        }
        default: { // سرب دائري دوّار
            formationName = "ORBIT SWARM";
            const int count = 12;
            for (int i = 0; i < count; ++i) {
                const float a = (i / float(count)) * 6.2831f;
                spawnChicken({kWorldW * 0.5f + std::cos(a) * 235.f,
                              185.f + std::sin(a) * 78.f},
                             4 + hpBonus, ChickenType::Ellipse);
                chickens_.back().phase = a; // طور المدار = الزاوية الابتدائية
            }
            break;
        }
    }

    if (!attractMode) {
        if (n == 1) {
            showBanner("MISSION " + std::to_string(mission_.load() + 1),
                       missionName(mission_.load()));
        } else {
            showBanner("WAVE " + std::to_string(n), formationName);
        }
        pushEvent(GameEventType::WaveStart);
    }
}

// ------------------------- الأسلحة -------------------------
void GameEngine::fireWeapons() {
    const Vec2 muzzle{player_.pos.x, player_.pos.y - 22.f};
    auto straight = [&](float ox) {
        bullets_.push_back({ {muzzle.x + ox, muzzle.y}, {0.f, -640.f} });
    };
    auto angled = [&](float ox, float deg) {
        const float a = deg * 3.14159f / 180.f;
        bullets_.push_back({ {muzzle.x + ox, muzzle.y - 4.f},
                             {std::sin(a) * 640.f, -std::cos(a) * 640.f} });
    };

    switch (player_.weaponLevel) {
        case 0: straight(0); break;
        case 1: straight(-13); straight(13); break;
        case 2: straight(0); angled(-15, -11); angled(15, 11); break;
        case 3: straight(-11); straight(11); angled(-20, -13); angled(20, 13); break;
        default:
            straight(0); angled(-14, -9); angled(14, 9); angled(-24, -18); angled(24, 18);
            break;
    }
    player_.fireCooldown = std::max(0.09f, 0.17f - player_.weaponLevel * 0.013f);
    pushEvent(GameEventType::Shoot, player_.pos.x, player_.pos.y);
}

void GameEngine::launchMissiles() {
    if (player_.missiles <= 0 || player_.missileCooldown > 0.f) return;
    player_.missileCooldown = 0.25f;

    auto spawnOne = [&](float ox, float vx) {
        Missile m;
        m.pos = {player_.pos.x + ox, player_.pos.y};
        m.vel = {vx, -260.f};
        m.targetId = 0;
        missiles_.push_back(m);
    };
    spawnOne(-26.f, -140.f);
    if (player_.weaponLevel >= 3) spawnOne(26.f, 140.f);

    player_.missiles--;
    pushEvent(GameEventType::MissileLaunch, player_.pos.x, player_.pos.y);
}

void GameEngine::layEgg(const Chicken& c, bool aimed, float speedMult) {
    const float speed = (175.f + float(scalingWave()) * 7.f) * speedMult;
    Vec2 vel{randf(-25.f, 25.f), speed};
    if (aimed) {
        Vec2 d = player_.pos - c.pos;
        const float len = length(d);
        if (len > 0.001f) vel = d * (speed / len);
    }
    Egg e;
    e.pos = {c.pos.x, c.pos.y + 24.f * c.scale};
    e.vel = vel;
    e.rot = randf(0.f, 6.2831f);
    e.vr = randf(-3.f, 3.f);
    eggs_.push_back(e);
    pushEvent(GameEventType::EggLob, c.pos.x, c.pos.y);
}

// ------------------------- ذكاء الدجاج والزعيم -------------------------
void GameEngine::moveChickens(float dt) {
    const bool activePlay = (state_ == GameState::Playing);

    for (auto& c : chickens_) {
        if (!c.alive) continue;
        if (c.hitFlash > 0.f) c.hitFlash -= dt;

        const bool enraged = c.type == ChickenType::Boss && c.maxHp > 0 &&
                             float(c.hp) < 0.3f * float(c.maxHp);
        const float freq = enraged ? 1.45f : 1.0f;

        switch (c.type) {
            case ChickenType::Row:
            case ChickenType::Vee:
                c.pos.x = c.base.x + std::sin(time_ * 0.9f * freq + c.phase) * 62.f;
                c.pos.y = c.base.y + std::sin(time_ * 1.35f * freq + c.phase) * 13.f;
                break;

            case ChickenType::Ellipse: {
                const float a = c.phase + time_ * 0.75f;
                c.pos.x = kWorldW * 0.5f + std::cos(a) * 235.f;
                c.pos.y = 185.f + std::sin(a) * 78.f;
                break;
            }

            case ChickenType::Dive: {
                const float formX = c.base.x + std::sin(time_ * 0.9f + c.phase) * 40.f;
                const float formY = c.base.y + std::sin(time_ * 1.3f + c.phase) * 10.f;
                if (!activePlay || c.diveMode == 0) {
                    c.pos = {formX, formY};
                    if (activePlay) {
                        c.diveTimer -= dt;
                        if (c.diveTimer <= 0.f) {
                            c.diveMode = 1;
                            c.diveTimer = 2.4f;
                            Vec2 d = player_.pos - c.pos;
                            const float len = length(d);
                            if (len > 0.001f) c.diveVel = d * (300.f / len);
                            burstFeathers({c.pos.x, c.pos.y + 18.f}, 3, false);
                        }
                    }
                } else if (c.diveMode == 1) {
                    Vec2 d = player_.pos - c.pos;
                    const float len = length(d);
                    if (len > 0.001f) {
                        c.diveVel = c.diveVel + (d * (310.f / len) - c.diveVel) * (1.6f * dt);
                    }
                    c.pos = c.pos + c.diveVel * dt;
                    c.diveTimer -= dt;
                    if (c.pos.y > kWorldH + 50.f || c.diveTimer <= 0.f) c.diveMode = 2;
                } else { // عودة للتشكيلة
                    Vec2 d = {formX - c.pos.x, formY - c.pos.y};
                    const float len = length(d);
                    if (len < 14.f) {
                        c.diveMode = 0;
                        c.diveTimer = randf(2.2f, 4.2f);
                    } else {
                        c.pos = c.pos + d * (300.f * dt / len);
                    }
                }
                break;
            }

            case ChickenType::Boss:
                c.pos.x = kWorldW * 0.5f + std::sin(time_ * 0.55f * freq) * 225.f;
                c.pos.y = 132.f + std::sin(time_ * 0.9f * freq) * 28.f;
                break;
        }
    }
}

void GameEngine::updateChickenWeapons(float dt) {
    const float diff = std::min(1.f + float(scalingWave() - 1) * 0.07f, 1.85f);

    // مناورات الزعيم أولاً (تمتلك عدّادات مستقلة)
    for (auto& c : chickens_) {
        if (!c.alive || c.type != ChickenType::Boss) continue;
        const bool enraged = c.maxHp > 0 && float(c.hp) < 0.3f * float(c.maxHp);
        const float rate = enraged ? 1.4f : 1.0f;

        c.barrageTimer -= dt * rate;
        if (c.barrageTimer <= 0.f) {
            c.barrageTimer = randf(1.5f, 2.2f) / diff;
            for (int k = -2; k <= 2; ++k) {
                const float a = 3.14159f * 0.5f + float(k) * 0.24f;
                Egg e;
                e.pos = {c.pos.x + k * 26.f, c.pos.y + 58.f};
                e.vel = {std::cos(a) * 215.f, std::sin(a) * 215.f};
                e.radius = 12.f;
                e.rot = randf(0.f, 6.f);
                e.vr = randf(-3.f, 3.f);
                eggs_.push_back(e);
            }
            pushEvent(GameEventType::EggLob, c.pos.x, c.pos.y);
        }

        c.summonTimer -= dt;
        if (c.summonTimer <= 0.f) {
            c.summonTimer = randf(6.5f, 9.f);
            int aliveHelpers = 0;
            for (const auto& o : chickens_) {
                if (o.alive && o.type != ChickenType::Boss) ++aliveHelpers;
            }
            if (aliveHelpers < 4) {
                spawnChicken({c.pos.x - 120.f, c.pos.y + 70.f},
                             3 + scalingWave() / 5, ChickenType::Row);
                spawnChicken({c.pos.x + 120.f, c.pos.y + 70.f},
                             3 + scalingWave() / 5, ChickenType::Row);
                addText({c.pos.x, c.pos.y + 86.f}, "CHICKS!", kPink, 20.f);
            }
        }
    }

    // قذف البيض العام
    for (auto& c : chickens_) {
        if (!c.alive) continue;
        if (c.pos.y > player_.pos.y - 40.f) continue;
        c.fireTimer -= dt;
        if (c.fireTimer <= 0.f) {
            if (c.type == ChickenType::Boss) {
                c.fireTimer = randf(0.9f, 1.6f) / diff;
                layEgg(c, true, 1.15f);
            } else {
                c.fireTimer = randf(1.6f, 3.6f) / diff;
                if (randf(0.f, 1.f) < 0.72f) {
                    layEgg(c, randf(0.f, 1.f) < 0.45f, 1.f);
                }
            }
        }
    }
}

// ------------------------- الضرر والقوى -------------------------
void GameEngine::damageChicken(Chicken& c, int dmg) {
    if (!c.alive) return;
    c.hp -= dmg;
    c.hitFlash = 0.09f;
    if (c.hp <= 0) {
        killChicken(c, true);
    } else {
        pushEvent(GameEventType::ChickHit, c.pos.x, c.pos.y);
    }
}

void GameEngine::killChicken(Chicken& c, bool awardScore) {
    if (!c.alive) return;
    c.alive = false;
    const bool boss = (c.type == ChickenType::Boss);

    burstFeathers(c.pos, boss ? 55 : 12, boss);
    burstSparks(c.pos, boss ? 42 : 14, kOrange);

    if (boss) {
        shake_ = std::max(shake_, 14.f);
        pushEvent(GameEventType::BossDie, c.pos.x, c.pos.y);
        pushEvent(GameEventType::Explosion, c.pos.x, c.pos.y);
        dropPowerUp({c.pos.x - 44.f, c.pos.y});
        dropPowerUp({c.pos.x + 44.f, c.pos.y});
        addText({c.pos.x, c.pos.y - 30.f}, "MOTHER HEN DOWN!", kPink, 30.f);
    } else {
        pushEvent(GameEventType::ChickDie, c.pos.x, c.pos.y);
        if (randf(0.f, 1.f) < 0.17f) dropPowerUp(c.pos);
    }

    if (awardScore) {
        kills_++;
        combo_++;
        comboTimer_ = 3.f;
        const int mult = std::clamp(combo_, 1, 5);
        const int pts = (boss ? 5000 : 100) * mult;
        score_.fetch_add(pts);
        coins_ += boss ? 50 : 2;
        addText(c.pos, "+" + std::to_string(pts), boss ? kGold : kWhite,
                boss ? 32.f : 18.f);
        if (combo_ == 5 || combo_ == 10 || combo_ == 20) {
            addText({player_.pos.x, player_.pos.y - 64.f},
                    "COMBO X" + std::to_string(mult), kOrange, 24.f);
        }
    }
}

void GameEngine::hitPlayer() {
    if (state_ != GameState::Playing || player_.invulnTimer > 0.f) return;

    if (player_.shield > 0) {
        player_.shield--;
        player_.invulnTimer = 0.7f;
        burstSparks(player_.pos, 10, kCyan);
        addText({player_.pos.x, player_.pos.y - 44.f}, "SHIELD!", kCyan, 22.f);
        pushEvent(GameEventType::ShieldBlock, player_.pos.x, player_.pos.y);
        return;
    }

    player_.lives--;
    lives_.store(player_.lives);
    player_.weaponLevel = std::max(0, player_.weaponLevel - 2);
    player_.invulnTimer = 2.2f;
    shake_ = std::max(shake_, 11.f);
    explosionAt(player_.pos, false);
    addText({player_.pos.x, player_.pos.y - 48.f}, "HIT!", kRed, 24.f);
    pushEvent(GameEventType::PlayerHit, player_.pos.x, player_.pos.y);

    if (player_.lives <= 0) {
        explosionAt(player_.pos, true);
        pushEvent(GameEventType::PlayerDie, player_.pos.x, player_.pos.y);
        for (auto& b : bullets_) b.alive = false;
        for (auto& e : eggs_) e.alive = false;
        for (auto& m : missiles_) m.alive = false;
        setState(GameState::GameOver);
        pushEvent(GameEventType::GameOver, 0.f, 0.f, score_.load());
    }
}

void GameEngine::dropPowerUp(Vec2 pos) {
    const float r = randf(0.f, 1.f);
    PowerKind kind = PowerKind::Weapon;
    if (r >= 0.86f) kind = PowerKind::Life;
    else if (r >= 0.68f) kind = PowerKind::Missile;
    else if (r >= 0.45f) kind = PowerKind::Shield;
    if (kind == PowerKind::Life && player_.lives >= 5) kind = PowerKind::Weapon;

    PowerUp p;
    p.pos = pos;
    p.kind = kind;
    p.phase = randf(0.f, 6.2831f);
    powerUps_.push_back(p);
}

void GameEngine::applyPowerUp(PowerKind kind) {
    const char* text = "";
    switch (kind) {
        case PowerKind::Weapon:
            player_.weaponLevel = std::min(5, player_.weaponLevel + 1);
            text = "WEAPON UP!";
            break;
        case PowerKind::Shield:
            player_.shield = std::min(2, player_.shield + 1);
            text = "SHIELD UP!";
            break;
        case PowerKind::Missile:
            player_.missiles = std::min(9, player_.missiles + 2);
            text = "+2 MISSILES";
            break;
        case PowerKind::Life:
            player_.lives = std::min(5, player_.lives + 1);
            lives_.store(player_.lives);
            text = "EXTRA LIFE!";
            break;
    }
    addText({player_.pos.x, player_.pos.y - 46.f}, text, kGold, 24.f);
    pushEvent(GameEventType::PowerUp, player_.pos.x, player_.pos.y);
}

// ------------------------- الجسيمات والنصوص -------------------------
void GameEngine::burstFeathers(Vec2 pos, int count, bool boss) {
    for (int i = 0; i < count; ++i) {
        Particle p;
        p.kind = 0;
        p.pos = {pos.x + randf(-14.f, 14.f), pos.y + randf(-10.f, 10.f)};
        p.vel = {randf(-120.f, 120.f), randf(-90.f, 60.f)};
        p.rot = randf(0.f, 6.2831f);
        p.vr = randf(-4.f, 4.f);
        p.size = randf(6.f, boss ? 17.f : 11.f);
        p.maxLife = p.life = randf(0.9f, 1.9f);
        p.color = kWhite;
        particles_.push_back(p);
    }
}

void GameEngine::burstSparks(Vec2 pos, int count, const std::array<float, 4>& color) {
    for (int i = 0; i < count; ++i) {
        const float a = randf(0.f, 6.2831f);
        const float sp = randf(60.f, 220.f);
        Particle p;
        p.kind = 1;
        p.pos = pos;
        p.vel = {std::cos(a) * sp, std::sin(a) * sp};
        p.size = randf(2.f, 5.f);
        p.maxLife = p.life = randf(0.3f, 0.8f);
        p.color = color;
        particles_.push_back(p);
    }
}

void GameEngine::explosionAt(Vec2 pos, bool big) {
    burstSparks(pos, big ? 38 : 18, kOrange);
    burstSparks(pos, big ? 16 : 8, kGold);
    burstFeathers(pos, big ? 22 : 10, false);
}

void GameEngine::addText(Vec2 pos, const std::string& text,
                         const std::array<float, 4>& color, float size) {
    FloatingText t;
    t.pos = pos;
    t.text = text;
    t.size = size;
    t.color = color;
    t.maxLife = t.life = 1.1f;
    texts_.push_back(std::move(t));
}

void GameEngine::showBanner(const std::string& text, const std::string& sub) {
    banner_.text = text;
    banner_.sub = sub;
    banner_.timer = 2.2f;
}

void GameEngine::pushEvent(GameEventType t, float x, float y, int value) {
    Event e;
    e.type = t; e.x = x; e.y = y; e.value = value;
    events_.push_back(e);
}

std::vector<Event> GameEngine::drainEvents() {
    std::vector<Event> out;
    out.swap(events_);
    return out;
}

const Chicken* GameEngine::findBoss() const {
    for (const auto& c : chickens_) {
        if (c.alive && c.type == ChickenType::Boss) return &c;
    }
    return nullptr;
}

// ------------------------- التحديث الرئيسي -------------------------
void GameEngine::update(float dt) {
    if (dt <= 0.f || !std::isfinite(dt)) return;
    dt = std::min(dt, 0.05f);

    drainInputs();

    if (state_ == GameState::Paused) return;

    time_ += dt;
    if (banner_.timer > 0.f) banner_.timer -= dt;
    if (shake_ > 0.f) shake_ = std::max(0.f, shake_ - 30.f * dt);

    // جسيمات ونصوص في كل الحالات غير الموقوفة
    for (auto& p : particles_) {
        p.life -= dt;
        if (p.life <= 0.f) { p.alive = false; continue; }
        if (p.kind == 0) { // ريشة: جاذبية ورفرفة
            p.vel.y += 170.f * dt;
            p.vel.x *= std::pow(0.985f, dt * 60.f);
            p.pos.x += p.vel.x * dt + std::sin(time_ * 6.f + p.rot) * 30.f * dt;
            p.pos.y += p.vel.y * dt;
        } else if (p.kind == 1) { // شرارة
            p.pos = p.pos + p.vel * dt;
            p.vel.y += 260.f * dt;
        } else { // دخان صاروخ: يتصاعد ويتلاشى
            p.pos = p.pos + p.vel * dt;
            p.vel.y -= 40.f * dt;
        }
        p.rot += p.vr * dt;
    }
    for (auto& t : texts_) {
        t.life -= dt;
        t.pos.y -= 34.f * dt;
    }

    if (state_ == GameState::Menu || state_ == GameState::GameOver ||
        state_ == GameState::MissionComplete) {
        moveChickens(dt); // حركة عرض هادئة بدون أي قتال
        // لا تجميد خلف اللوحات: المقذوفات والقوى تنساب وتختفي تدريجياً
        for (auto& b : bullets_) {
            b.pos = b.pos + b.vel * dt;
            if (b.pos.y < -20.f || b.pos.x < -20.f || b.pos.x > kWorldW + 20.f) b.alive = false;
        }
        for (auto& e : eggs_) {
            e.pos = e.pos + e.vel * dt;
            e.rot += e.vr * dt;
            if (e.pos.y > kWorldH + 24.f || e.pos.x < -24.f || e.pos.x > kWorldW + 24.f) e.alive = false;
        }
        for (auto& p : powerUps_) {
            p.pos.y += 60.f * dt;
            p.pos.x += std::sin(time_ * 3.f + p.phase) * 22.f * dt;
            if (p.pos.y > kWorldH + 24.f) p.alive = false;
        }
        auto eraseDeadIdle = [](auto& v) {
            v.erase(std::remove_if(v.begin(), v.end(),
                                    [](const auto& o) { return !o.alive; }), v.end());
        };
        eraseDeadIdle(bullets_);
        eraseDeadIdle(eggs_);
        eraseDeadIdle(powerUps_);
        return;
    }

    // ==================== Playing ====================
    if (player_.invulnTimer > 0.f) player_.invulnTimer -= dt;
    if (player_.missileCooldown > 0.f) player_.missileCooldown -= dt;

    // حركة اللاعب نحو هدف اللمس بسلاسة
    if (touchActive_) {
        Vec2 d = touchTarget_ - player_.pos;
        player_.tilt = std::clamp(d.x * 0.0018f, -0.28f, 0.28f);
        const float k = std::min(1.f, 17.f * dt);
        player_.pos = player_.pos + d * k;
    } else {
        player_.tilt *= 0.82f;
    }
    player_.pos.x = std::clamp(player_.pos.x, 32.f, kWorldW - 32.f);
    player_.pos.y = std::clamp(player_.pos.y, 90.f, kWorldH - 34.f);

    // إطلاق النار التلقائي (أسلوب الموبايل المفضل — قابل للتبديل من Java لاحقاً)
    player_.fireCooldown -= dt;
    if (player_.fireCooldown <= 0.f) fireWeapons();

    // الصواريخ الموجّهة
    for (auto& m : missiles_) {
        const Chicken* target = nullptr;
        float bestD = 1e18f;
        for (const auto& c : chickens_) {
            if (!c.alive) continue;
            const float d = lengthSq(c.pos - m.pos);
            const float bonus = (c.id == m.targetId) ? 0.f : 1e12f;
            if (d + bonus < bestD) { bestD = d + bonus; target = &c; }
        }
        if (target) {
            Vec2 d = target->pos - m.pos;
            const float len = length(d);
            if (len > 0.001f) {
                Vec2 desired = d * (540.f / len);
                m.vel = m.vel + (desired - m.vel) * std::min(1.f, 6.f * dt);
            }
        }
        m.pos = m.pos + m.vel * dt;
        m.trail -= dt;
        if (m.trail <= 0.f) {
            m.trail = 0.03f;
            Particle smoke;
            smoke.kind = 2;
            smoke.pos = {m.pos.x, m.pos.y + 7.f};
            smoke.vel = {randf(-16.f, 16.f), randf(20.f, 70.f)};
            smoke.size = randf(4.f, 8.f);
            smoke.maxLife = smoke.life = 0.35f;
            smoke.color = {1.f, 0.65f, 0.4f, 0.8f};
            particles_.push_back(smoke);
        }
        if (m.pos.y < -30.f || m.pos.x < -30.f || m.pos.x > kWorldW + 30.f ||
            m.pos.y > kWorldH + 30.f) {
            m.alive = false;
        }
    }

    moveChickens(dt);
    updateChickenWeapons(dt);

    // حركة المقذوفات والقوى
    for (auto& b : bullets_) {
        b.pos = b.pos + b.vel * dt;
        if (b.pos.y < -20.f || b.pos.x < -20.f || b.pos.x > kWorldW + 20.f) b.alive = false;
    }
    for (auto& e : eggs_) {
        e.pos = e.pos + e.vel * dt;
        e.rot += e.vr * dt;
        if (e.pos.y > kWorldH + 24.f || e.pos.x < -24.f || e.pos.x > kWorldW + 24.f) e.alive = false;
    }
    for (auto& p : powerUps_) {
        p.pos.y += 95.f * dt;
        p.pos.x += std::sin(time_ * 3.f + p.phase) * 22.f * dt;
        if (p.pos.y > kWorldH + 24.f) p.alive = false;
    }

    // صاروخ × دجاج
    for (auto& m : missiles_) {
        if (!m.alive) continue;
        for (auto& c : chickens_) {
            if (!c.alive) continue;
            if (circleHit(m.pos, m.radius, c.pos, 27.f * c.scale + 2.f)) {
                damageChicken(c, m.dmg);
                explosionAt(m.pos, false);
                pushEvent(GameEventType::Explosion, m.pos.x, m.pos.y);
                m.alive = false;
                break;
            }
        }
    }

    // رصاص × دجاج
    for (auto& b : bullets_) {
        if (!b.alive) continue;
        for (auto& c : chickens_) {
            if (!c.alive) continue;
            if (circleHit(b.pos, b.radius, c.pos, 26.f * c.scale)) {
                damageChicken(c, 1);
                b.alive = false;
                break;
            }
        }
    }

    // بيض × لاعب
    for (auto& e : eggs_) {
        if (!e.alive) continue;
        const float rr = e.radius + player_.radius - 4.f;
        if (lengthSq(e.pos - player_.pos) < rr * rr) {
            e.alive = false;
            hitPlayer();
            if (state_ != GameState::Playing) return; // انتهت اللعبة منتصف الخطوة
        }
    }

    // دجاج × لاعب (انتحاري، والزعيم يبقى حياً)
    for (auto& c : chickens_) {
        if (!c.alive) continue;
        const float rr = 25.f * c.scale + player_.radius - 6.f;
        if (lengthSq(c.pos - player_.pos) < rr * rr) {
            if (c.type != ChickenType::Boss) killChicken(c, false);
            hitPlayer();
            if (state_ != GameState::Playing) return;
        }
    }

    // قوى × لاعب
    for (auto& p : powerUps_) {
        if (!p.alive) continue;
        if (circleHit(p.pos, 20.f, player_.pos, player_.radius + 4.f)) {
            applyPowerUp(p.kind);
            p.alive = false;
        }
    }

    // تنظيف الكيانات الميتة/منتهية الصلاحية
    auto eraseDead = [](auto& v) {
        v.erase(std::remove_if(v.begin(), v.end(),
                                [](const auto& o) { return !o.alive; }), v.end());
    };
    eraseDead(bullets_);
    eraseDead(eggs_);
    eraseDead(missiles_);
    eraseDead(powerUps_);
    eraseDead(chickens_);
    particles_.erase(std::remove_if(particles_.begin(), particles_.end(),
                                     [](const Particle& p) { return !p.alive; }),
                      particles_.end());
    texts_.erase(std::remove_if(texts_.begin(), texts_.end(),
                                 [](const FloatingText& t) { return t.life <= 0.f; }),
                  texts_.end());

    // الكومبو
    if (comboTimer_ > 0.f) {
        comboTimer_ -= dt;
        if (comboTimer_ <= 0.f) combo_ = 0;
    }

    // انتهاء الموجة؟
    if (chickens_.empty()) {
        if (wave_.load() >= kWavesPerMission) {
            completeMission(); // موجة الزعيم الأخيرة: المهمة اكتملت
        } else if (!pendingNextWave_) {
            pendingNextWave_ = true;
            waveDelay_ = 1.8f;
            score_.fetch_add(1000);
            coins_ += 10;
            showBanner("WAVE CLEAR", "+1000 BONUS");
            pushEvent(GameEventType::WaveClear);
        } else {
            waveDelay_ -= dt;
            if (waveDelay_ <= 0.f) {
                startWave(wave_.load() + 1, false);
            }
        }
    }
}

} // namespace harb
