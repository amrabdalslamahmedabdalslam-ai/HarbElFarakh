// ============================================================
//  host_test.cpp — اختبار مضيف (Host Test) لمحرك C++
//  يُبنى ويُشغَّل بدون Android:
//    g++ -std=c++17 -O2 -I app/src/main/cpp/engine app/src/main/cpp/engine/game_engine.cpp app/src/main/cpp/engine/atlas.cpp native-tests/host_test.cpp -o /tmp/harb_host_test
//  يتحقق من: الأطلس، حالات اللعبة، تقدم الموجات ببوت لاعب،
//  ظهور وهزيمة الزعيم (الموجة 5)، الإيقاف المؤقت، الموت وإعادة البدء.
// ============================================================
#include "game_engine.h"
#include "atlas.h"

#include <algorithm>
#include <cmath>
#include <cstdio>
#include <string>

using namespace harb;

static int gFailures = 0;
static int gChecks = 0;

static void expect(bool cond, const std::string& msg) {
    ++gChecks;
    if (cond) {
        std::printf("  PASS  %s\n", msg.c_str());
    } else {
        ++gFailures;
        std::printf("  FAIL  %s\n", msg.c_str());
    }
}

// بوت اختبار قوي: بحث ثنائي الأبعاد عن موقع آمن مع تنبؤ بمسارات البيض
// (Closest Approach خلال 0.95 ثانية). هدفه التحقق من تقدم الأنظمة
// كاملة (موجات/زعيم/مسح) وليس قياس توازن الصعوبة البشرية.
struct BotOutcome {
    int maxWave = 0;
    bool bossSeen = false;
    bool missionDone = false;
    bool gameOver = false;
    double seconds = 0;
};

static BotOutcome runBot(GameEngine& e, double maxSeconds, double sweepPhase) {
    BotOutcome out;
    const float dt = 1.f / 120.f;
    const float baselineY = GameEngine::kWorldH - 70.f;
    double missileAt = 1.0;

    for (double t = 0; t < maxSeconds; t += dt) {
        out.seconds = t;
        if (e.state() == GameState::GameOver) { out.gameOver = true; break; }

        const Chicken* boss = e.findBoss();
        if (boss) out.bossSeen = true;
        out.maxWave = std::max(out.maxWave, e.wave());
        if (e.state() == GameState::MissionComplete) { out.missionDone = true; break; }

        const Player& pl = e.player();
        // مطاردة أخفض دجاجة مع Strafe جيبي سريع لكسر تصويب البيض،
        // وأولوية لالتقاط القوى الساقطة (تراكم قوة النيران = DPS أعلى).
        const Chicken* prey = boss;
        if (!prey) {
            float bestY = -1e18f;
            for (const auto& c : e.chickens()) {
                if (c.alive && c.pos.y > bestY) { bestY = c.pos.y; prey = &c; }
            }
        }
        const PowerUp* drop = nullptr;
        {
            float bestY = -1e18f;
            for (const auto& pu : e.powerups()) {
                if (pu.alive && pu.pos.y > bestY) { bestY = pu.pos.y; drop = &pu; }
            }
        }
        const float strafe = float(std::sin(t * 2.6 + sweepPhase) * 85.0) * (boss ? 0.45f : 1.0f);
        float desiredX = prey ? prey->pos.x + strafe : pl.pos.x;
        if (drop && drop->pos.y > pl.pos.y - 340.f) {
            desiredX = drop->pos.x + strafe * 0.3f;
        }
        const float desiredY = baselineY + float(std::sin(t * 3.1 + sweepPhase) * 18.0);

        auto dangerAt = [&](float cx, float cy) {
            float danger = 0.f;
            for (const auto& egg : e.eggs()) {
                if (!egg.alive) continue;
                const float v2 = lengthSq(egg.vel);
                if (v2 < 1.f) continue;
                const Vec2 rel{cx - egg.pos.x, cy - egg.pos.y};
                float tc = (rel.x * egg.vel.x + rel.y * egg.vel.y) / v2;
                tc = std::clamp(tc, 0.f, 0.95f);
                const Vec2 closest{egg.pos.x + egg.vel.x * tc,
                                   egg.pos.y + egg.vel.y * tc};
                const float d = std::hypot(closest.x - cx, closest.y - cy);
                if (d < 62.f) danger += (62.f - d) * (1.35f - tc) * 38.f;
            }
            for (const auto& c : e.chickens()) {
                if (!c.alive) continue;
                const float d = std::hypot(c.pos.x - cx, c.pos.y - cy);
                const float thresh = 55.f + 26.f * c.scale;
                if (d < thresh) danger += (thresh - d) * 18.f;
            }
            return danger;
        };

        const float xOffs[] = {-120.f, -80.f, -40.f, 0.f, 40.f, 80.f, 120.f};
        const float yOffs[] = {-70.f, -35.f, 0.f, 35.f};

        float bestScore = 1e18f;
        Vec2 target{desiredX, desiredY};
        for (float xo : xOffs) {
            for (float yo : yOffs) {
                const float cx = std::clamp(desiredX + xo, 40.f,
                                            GameEngine::kWorldW - 40.f);
                const float cy = std::clamp(desiredY + yo, 200.f,
                                            GameEngine::kWorldH - 34.f);
                const float moveDist = std::hypot(cx - pl.pos.x, cy - pl.pos.y);
                const float score = dangerAt(cx, cy) * 9.f +
                                    std::hypot(cx - desiredX, cy - desiredY) * 0.45f +
                                    moveDist * 0.08f;
                if (score < bestScore) {
                    bestScore = score;
                    target = {cx, cy};
                }
            }
        }

        e.enqueueTouchPx(target.x, target.y, true);

        if (t >= missileAt && pl.missiles > 0) {
            e.enqueueCommand(Command::LaunchMissile);
            missileAt = t + (boss ? 0.8 : 1.2);
        }

        e.update(dt);
        e.drainEvents(); // كأن الجسر يستهلك الأحداث كل إطار
    }
    out.maxWave = std::max(out.maxWave, e.wave());
    return out;
}

static void step(GameEngine& e, int count, float dt = 1.f / 120.f) {
    for (int i = 0; i < count; ++i) {
        e.update(dt);
        e.drainEvents();
    }
}

int main() {
    std::printf("== HarbElFarakh host engine tests ==\n");

    // ---------- 1) الأطلس الإجرائي ----------
    std::printf("[atlas]\n");
    TextureAtlas atlas;
    expect(atlas.pixels.size() == size_t(TextureAtlas::kW) *
                                       size_t(TextureAtlas::kH) * 4,
           "atlas is 1024x1024 RGBA");
    expect(atlas.countOpaque(atlas.ship) > 800, "ship sprite has substantial opaque pixels");
    expect(atlas.countOpaque(atlas.chickenA) > 800, "chicken sprite drawn");
    expect(atlas.countOpaque(atlas.chickenB) > 800, "chicken flap frame B drawn");
    expect(atlas.countOpaque(atlas.boss) > 4000, "boss sprite drawn (256x256)");
    expect(atlas.countOpaque(atlas.egg) > 250, "egg sprite drawn");
    expect(atlas.countOpaque(atlas.background) > 200000, "background fully painted");
    {
        const SpriteRect g = atlas.glyphRect('A');
        expect(atlas.glyphExists('A') && atlas.countOpaque(g) > 30,
               "glyph 'A' renders to pixels");
        const SpriteRect g5 = atlas.glyphRect('5');
        expect(atlas.countOpaque(g5) > 25, "glyph '5' renders");
        expect(!atlas.glyphExists('#'), "unknown glyph '#' reported missing");
        expect(atlas.glyphRect('A').x != atlas.glyphRect('B').x,
               "distinct glyph cells");
    }

    // ---------- 2) القائمة ووضع الجذب ----------
    std::printf("[menu attract]\n");
    {
        GameEngine e;
        e.init();
        e.resizeSurface(960, 640);
        expect(e.state() == GameState::Menu, "initial state is Menu");
        expect(e.chickens().size() >= 6, "attract formation spawned");
        const float px = e.player().pos.x;
        step(e, 240);
        expect(e.state() == GameState::Menu, "menu stays passive after 240 steps");
        expect(e.score() == 0, "no score in menu");
        expect(e.player().pos.x == px, "player idle in menu");
        bool anyAlive = false;
        for (const auto& c : e.chickens()) anyAlive = anyAlive || c.alive;
        expect(anyAlive, "attract chickens keep flying");
    }

    // ---------- 3) اللعب والتقدم حتى الزعيم وهزيمته ----------
    std::printf("[gameplay progression]\n");
    bool missionDone = false;
    bool missionFlowChecked = false;
    int totalKills = 0;
    for (int attempt = 1; attempt <= 24 && !missionDone; ++attempt) {
        GameEngine e;
        e.init();
        e.seedRandom(1000u + unsigned(attempt) * 7919u); // محاولة مختلفة فعلياً
        e.resizeSurface(960, 640);
        e.enqueueCommand(Command::StartGame);
        e.update(1.f / 120.f);
        e.drainEvents();
        expect(e.state() == GameState::Playing, "start command -> Playing");
        if (attempt == 1) {
            expect(e.wave() == 1, "run starts at wave 1");
        }
        BotOutcome r = runBot(e, 420.0, attempt * 1.37);
        totalKills += e.kills();
        std::printf("  attempt %d: wave=%d bossSeen=%d missionDone=%d "
                    "gameOver=%d score=%d kills=%d sim=%.0fs lives=%d weapon=%d\n",
                    attempt, r.maxWave, int(r.bossSeen), int(r.missionDone),
                    int(r.gameOver), e.score(), e.kills(), r.seconds,
                    e.player().lives, e.player().weaponLevel);
        if (r.missionDone) missionDone = true;
        if (r.missionDone && !missionFlowChecked) {
            missionFlowChecked = true;
            expect(e.state() == GameState::MissionComplete,
                   "boss wave clear -> MissionComplete state");
            expect(e.stateCode() == int(GameState::MissionComplete),
                   "stateCode published for JNI matches MissionComplete");
            expect(e.missionIndex() == 0, "completed mission 0");
            expect(e.lives() == e.player().lives, "lives getter mirrors player lives");
            const int scoreAfterWin = e.score();
            // التالي: المحرك جهّز المهمة اللاحقة تلقائياً عند الإكمال
            e.enqueueCommand(Command::StartGame);
            step(e, 3);
            expect(e.state() == GameState::Playing, "start from complete -> Playing next mission");
            expect(e.missionIndex() == 1, "auto-selected next mission is 1");
            expect(e.wave() == 1, "next mission starts at wave 1");
            expect(e.player().lives == 3 && e.lives() == 3, "next mission restores lives");
            expect(e.score() >= scoreAfterWin, "score carries into next mission");
            // setMission أثناء اللعب لا تبدّل المهمة الجارية
            e.setMission(5);
            step(e, 5);
            expect(e.missionIndex() == 1, "setMission mid-game does not switch current mission");
            e.enqueueCommand(Command::ToMenu);
            step(e, 3);
            expect(e.state() == GameState::Menu && e.missionIndex() == 5,
                   "selected mission applies to menu attract");
            expect(e.galaxy() == 1, "new session resets galaxy to 1");
        }
        expect(r.maxWave >= 2, "bot cleared wave 1 (wave system advances)");
    }
    expect(missionDone, "bot completed mission 1 (boss defeated on wave 5)");
    std::printf("  total chicken kills across attempts: %d\n", totalKills);

    // ---------- 4) الإيقاف المؤقت يجمّد المحاكاة ----------
    std::printf("[pause]\n");
    {
        GameEngine e;
        e.init();
        e.resizeSurface(960, 640);
        e.enqueueCommand(Command::StartGame);
        step(e, 120);
        expect(!e.chickens().empty(), "chickens exist before pause");
        const Vec2 p0 = e.player().pos;
        const Vec2 c0 = e.chickens().front().pos;
        const float t0 = e.time();
        const int s0 = e.score();

        e.enqueueCommand(Command::Pause);
        step(e, 5);
        expect(e.state() == GameState::Paused, "pause command -> Paused");
        step(e, 240);
        expect(e.time() == t0, "engine time frozen while paused");
        expect(e.player().pos.x == p0.x && e.player().pos.y == p0.y,
               "player frozen while paused");
        expect(e.chickens().front().pos.x == c0.x &&
               e.chickens().front().pos.y == c0.y,
               "chickens frozen while paused");
        expect(e.score() == s0, "score frozen while paused");

        e.enqueueCommand(Command::Resume);
        step(e, 5);
        expect(e.state() == GameState::Playing, "resume -> Playing");
        step(e, 60);
        expect(e.time() > t0, "time advances after resume");
    }

    // ---------- 5) الموت الخامل وإعادة البدء ----------
    std::printf("[game over / restart]\n");
    {
        GameEngine e;
        e.init();
        e.resizeSurface(960, 640);
        e.enqueueCommand(Command::StartGame);
        step(e, 3);
        bool died = false;
        for (int i = 0; i < 90 * 120; ++i) {
            e.update(1.f / 120.f);
            e.drainEvents();
            if (e.state() == GameState::GameOver) { died = true; break; }
        }
        expect(died, "stationary player eventually dies to eggs (collision works)");
        expect(e.stateCode() == int(GameState::GameOver),
               "stateCode published for JNI matches GameOver");

        e.enqueueCommand(Command::Restart);
        step(e, 3);
        expect(e.state() == GameState::Playing, "restart -> Playing");
        expect(e.wave() == 1 && e.score() == 0, "restart retries mission from its start snapshot");
        expect(e.player().lives == 3, "restart restores lives");

        // أمر غير صالح لا يجب أن يُنهي البرنامج أو يغيّر الحالة
        e.enqueueCommand(static_cast<Command>(99));
        step(e, 3);
        expect(e.state() == GameState::Playing, "invalid command ignored safely");
    }

    // ---------- 6) اختيار المهمات وقيمه الحدّية ----------
    std::printf("[mission selection]\n");
    {
        GameEngine e;
        e.init();
        e.resizeSurface(960, 640);
        expect(GameEngine::kMissionCount == 10, "mission count is 10");
        expect(GameEngine::kWavesPerMission == 5, "5 waves per mission (boss last)");
        expect(std::string(GameEngine::missionName(0)) == "FIRST FLIGHT", "mission 1 banner name");
        expect(std::string(GameEngine::missionName(999)) == "MISSION",
               "out-of-range mission name fallback");
        e.setMission(3);
        e.enqueueCommand(Command::StartGame);
        step(e, 3);
        expect(e.missionIndex() == 3 && e.wave() == 1, "setMission(3) starts mission 4 wave 1");
        e.setMission(99); // مرفوض
        e.setMission(-1); // مرفوض
        e.enqueueCommand(Command::ToMenu);
        step(e, 3);
        expect(e.missionIndex() == 3, "invalid setMission values ignored");
    }

    std::printf("== %d/%d checks passed, %d failures ==\n",
                gChecks - gFailures, gChecks, gFailures);
    return gFailures == 0 ? 0 : 1;
}
