// ============================================================
//  HarbElFarakhGame.cs — نسخة Unity من لعبة حرب الفراخ
//  ------------------------------------------------------------
//  سكربت واحد مكتمل ذاتياً (Bootstrap عند التحميل):
//  - يُنشئ الكاميرا والخلفية والسفينة وكل الكائنات عند Play
//    حتى في مشهد فارغ (لا حاجة لأي Assets خارجية).
//  - كل الـ Sprites مولّدة إجرائياً بـ Texture2D في وقت التشغيل.
//  - منطق اللعبة مطابق لمنطق محرك C++ في المشروع الأصلي:
//    موجات وتشكيلات، زعيم كل 5 موجات، بيض موجّه، قوى،
//    صواريخ موجّهة، جسيمات، كومبو، حالات Menu/Playing/Paused/GameOver.
//  - واجهة HUD والقوائم عبر OnGUI (مناسبة كـ Prototype قابل للبناء فوراً).
//
//  ملحوظة تكامل مستقبلية: يمكن لاحقاً استبدال منطق هذه النسخة
//  بمحرك C++ الأصلي عبر Native Plugin (DllImport) مع بقاء
//  العرض في Unity — انظر docs/UNITY_CLOUD_BUILD_AR.md
// ============================================================
using System.Collections.Generic;
using UnityEngine;

namespace HarbElFarakh.Unity
{
    public class HarbElFarakhGame : MonoBehaviour
    {
        [RuntimeInitializeOnLoadMethod(RuntimeInitializeLoadType.AfterSceneLoad)]
        private static void Boot()
        {
            if (FindObjectOfType<HarbElFarakhGame>() != null) return;
            var go = new GameObject("HarbElFarakhGame");
            go.AddComponent<HarbElFarakhGame>();
        }

        private enum GameState { Menu, Playing, Paused, GameOver }
        private enum ChickenType { Row, Vee, Dive, Ellipse, Boss }
        private enum PowerKind { Weapon = 0, Shield = 1, Missile = 2, Life = 3 }

        private class Chicken
        {
            public GameObject go; public SpriteRenderer sr;
            public Vector2 pos; public Vector2 basePos;
            public int hp; public int maxHp;
            public ChickenType type; public float phase; public float fireT;
            public float scaleF = 1f; public float hitFlash;
            public int diveMode; public float diveTimer; public Vector2 diveVel;
            public float summonT = 6f; public float barrageT = 2.2f;
            public bool dead;
        }
        private class Bullet { public GameObject go; public Vector2 pos; public Vector2 vel; public float r = 5f; }
        private class Egg { public GameObject go; public Vector2 pos; public Vector2 vel; public float rot; public float vr; public float r = 11f; }
        private class Missile { public GameObject go; public Vector2 pos; public Vector2 vel; public float trail; }
        private class Power { public GameObject go; public Vector2 pos; public PowerKind kind; public float phase; }
        private class Particle
        {
            public GameObject go; public SpriteRenderer sr;
            public Vector2 pos; public Vector2 vel;
            public float rot; public float vr; public float life; public float maxLife;
            public int kind; public Color tint; public Vector3 baseScale;
        }

        private const float W = 960f;
        private const float H = 640f;
        private const float S = 0.01f; // world units per logical pixel

        private GameState state = GameState.Menu;
        private float time;
        private int score, coins, wave = 1, combo, kills;
        private float comboTimer, shake, bannerTimer, waveTimer;
        private bool pendingWave;
        private string bannerText = "", bannerSub = "";
        private string msgText = ""; private float msgTimer;

        // اللاعب
        private Vector2 playerPos;
        private int lives = 3, weapon, shield, missiles = 2;
        private float fireCd, missileCd, invuln, tilt;

        private readonly List<Chicken> chickens = new List<Chicken>();
        private readonly List<Bullet> bullets = new List<Bullet>();
        private readonly List<Egg> eggs = new List<Egg>();
        private readonly List<Missile> missilesL = new List<Missile>();
        private readonly List<Power> powers = new List<Power>();
        private readonly List<Particle> particles = new List<Particle>();

        private Camera cam;
        private AudioSource audioSrc;
        private AudioClip clipShoot, clipBoom, clipPower, clipWarn, clipClick;
        private bool muted;
        private float shootSfxT;

        private GameObject playerGo, flameGo, shieldGo;
        private Sprite sprShip, sprChickenA, sprChickenB, sprBoss, sprEgg, sprBullet,
            sprMissile, sprFlame, sprFeather, sprSoft, sprHeart, sprBg;
        private readonly Sprite[] sprPower = new Sprite[4];

        private Vector2 pointerTarget;
        private bool pointerActive;
        private Vector3 lastMouse;
        private bool prevPointerDown;
        private float tapDownTime; private Vector2 tapDownPos;
        private float lastTapTime = -10f; private Vector2 lastTapPos;

        // ------------------ إعداد ------------------
        private void Awake()
        {
            SetupCamera();
            BuildSprites();
            audioSrc = gameObject.AddComponent<AudioSource>();
            clipShoot = MakeTone("shoot", 880f, 220f, 0.08f, true);
            clipBoom = MakeNoise("boom", 0.3f);
            clipPower = MakeTone("power", 660f, 990f, 0.18f, false);
            clipWarn = MakeTone("warn", 440f, 880f, 0.3f, true);
            clipClick = MakeTone("click", 900f, 700f, 0.05f, false);

            playerGo = SpawnSprite(sprShip, PlayerStart(), 124f / 128f, 124f / 128f, 4, Color.white);
            flameGo = SpawnSprite(sprFlame, PlayerStart(), 38f / 32f, 52f / 48f, 2, new Color(1f, 1f, 1f, 0.95f));
            shieldGo = SpawnSprite(sprSoft, PlayerStart(), 158f / 48f, 158f / 48f, 3, new Color(0.3f, 0.75f, 1f, 0.32f));
            shieldGo.SetActive(false);

            ResetRun();
            state = GameState.Menu;
            StartWave(1, true);
        }

        private static Vector2 PlayerStart() { return new Vector2(W * 0.5f, H - 70f); }

        private void SetupCamera()
        {
            cam = Camera.main;
            if (cam == null)
            {
                var go = new GameObject("Main Camera");
                go.tag = "MainCamera";
                cam = go.AddComponent<Camera>();
            }
            cam.orthographic = true;
            cam.orthographicSize = 3.2f;
            cam.clearFlags = CameraClearFlags.SolidColor;
            cam.backgroundColor = new Color(0.03f, 0.02f, 0.09f);
            cam.transform.position = new Vector3(0f, 0f, -10f);
            cam.transform.rotation = Quaternion.identity;
        }

        private static Vector3 L2W(Vector2 p, float z)
        {
            return new Vector3((p.x - W * 0.5f) * S, (H * 0.5f - p.y) * S, z);
        }

        private Vector2 PointerToLogical(Vector3 screenPos)
        {
            float dist = -cam.transform.position.z;
            Vector3 w = cam.ScreenToWorldPoint(new Vector3(screenPos.x, screenPos.y, dist));
            return new Vector2(w.x / S + W * 0.5f, H * 0.5f - w.y / S);
        }

        private static float RotForVelocity(Vector2 logicalVel)
        {
            // السرعة المنطقية (y للأسفل) -> دوران حول Z في عالم Unity (y للأعلى)
            return Mathf.Rad2Deg(Mathf.Atan2(-logicalVel.x, -logicalVel.y));
        }

        private GameObject SpawnSprite(Sprite spr, Vector2 logicalPos, float sx, float sy,
            int order, Color tint)
        {
            var go = new GameObject("ent");
            var sr = go.AddComponent<SpriteRenderer>();
            sr.sprite = spr;
            sr.color = tint;
            sr.sortingOrder = order;
            go.transform.position = L2W(logicalPos, 0f);
            go.transform.localScale = new Vector3(sx, sy, 1f);
            return go;
        }

        private static void Sync(GameObject go, Vector2 logicalPos, float rotDeg)
        {
            Vector3 p = L2W(logicalPos, go.transform.position.z);
            go.transform.position = p;
            go.transform.rotation = Quaternion.Euler(0f, 0f, rotDeg);
        }

        // ------------------ توليد الـ Sprites ------------------
        private static Texture2D NewTex(int w, int h)
        {
            var t = new Texture2D(w, h, TextureFormat.RGBA32, false);
            t.filterMode = FilterMode.Bilinear;
            t.wrapMode = TextureWrapMode.Clamp;
            var px = new Color[w * h];
            var clear = new Color(0f, 0f, 0f, 0f);
            for (int i = 0; i < px.Length; i++) px[i] = clear;
            t.SetPixels(px);
            return t;
        }

        private static void Pix(Texture2D t, int x, int y, Color c)
        {
            if (x >= 0 && y >= 0 && x < t.width && y < t.height) t.SetPixel(x, y, c);
        }

        private static void Ellipse(Texture2D t, float cx, float cy, float rx, float ry, Color c)
        {
            int x0 = Mathf.Max(0, Mathf.FloorToInt(cx - rx));
            int x1 = Mathf.Min(t.width - 1, Mathf.CeilToInt(cx + rx));
            int y0 = Mathf.Max(0, Mathf.FloorToInt(cy - ry));
            int y1 = Mathf.Min(t.height - 1, Mathf.CeilToInt(cy + ry));
            for (int y = y0; y <= y1; y++)
                for (int x = x0; x <= x1; x++)
                {
                    float dx = (x + 0.5f - cx) / rx;
                    float dy = (y + 0.5f - cy) / ry;
                    if (dx * dx + dy * dy <= 1f) Pix(t, x, y, c);
                }
        }

        private static void RectFill(Texture2D t, float x, float y, float w, float h, Color c)
        {
            int x0 = Mathf.Max(0, Mathf.RoundToInt(x));
            int y0 = Mathf.Max(0, Mathf.RoundToInt(y));
            int x1 = Mathf.Min(t.width - 1, Mathf.RoundToInt(x + w));
            int y1 = Mathf.Min(t.height - 1, Mathf.RoundToInt(y + h));
            for (int yy = y0; yy <= y1; yy++)
                for (int xx = x0; xx <= x1; xx++) Pix(t, xx, yy, c);
        }

        private static float Sign2(Vector2 a, Vector2 b, Vector2 c)
        {
            return (a.x - c.x) * (b.y - c.y) - (b.x - c.x) * (a.y - c.y);
        }

        private static void Tri(Texture2D t, Vector2 a, Vector2 b, Vector2 c, Color col)
        {
            int x0 = Mathf.Max(0, Mathf.FloorToInt(Mathf.Min(a.x, Mathf.Min(b.x, c.x))));
            int x1 = Mathf.Min(t.width - 1, Mathf.CeilToInt(Mathf.Max(a.x, Mathf.Max(b.x, c.x))));
            int y0 = Mathf.Max(0, Mathf.FloorToInt(Mathf.Min(a.y, Mathf.Min(b.y, c.y))));
            int y1 = Mathf.Min(t.height - 1, Mathf.CeilToInt(Mathf.Max(a.y, Mathf.Max(b.y, c.y))));
            for (int y = y0; y <= y1; y++)
                for (int x = x0; x <= x1; x++)
                {
                    var p = new Vector2(x + 0.5f, y + 0.5f);
                    float d1 = Sign2(p, a, b), d2 = Sign2(p, b, c), d3 = Sign2(p, c, a);
                    bool neg = d1 < 0 || d2 < 0 || d3 < 0;
                    bool pos = d1 > 0 || d2 > 0 || d3 > 0;
                    if (!(neg && pos)) Pix(t, x, y, col);
                }
        }

        private static void Poly(Texture2D t, Vector2[] pts, Color col)
        {
            for (int i = 1; i + 1 < pts.Length; i++) Tri(t, pts[0], pts[i], pts[i + 1], col);
        }

        private static void LineStroke(Texture2D t, Vector2 a, Vector2 b, float width, Color c)
        {
            float len = Vector2.Distance(a, b);
            int steps = Mathf.Max(1, Mathf.RoundToInt(len * 2f));
            float r = width * 0.5f + 0.4f;
            for (int i = 0; i <= steps; i++)
            {
                Vector2 p = Vector2.Lerp(a, b, (float)i / steps);
                Ellipse(t, p.x, p.y, r, r, c);
            }
        }

        private static Sprite MakeSprite(Texture2D t)
        {
            t.Apply();
            return Sprite.Create(t, new Rect(0, 0, t.width, t.height), new Vector2(0.5f, 0.5f), 100f);
        }

        private void BuildSprites()
        {
            // السفينة (إحداثيات y للأعلى داخل الخريطة)
            {
                var t = NewTex(128, 128);
                var wing = new Color(1f, 0.44f, 0.26f);
                var wingDark = new Color(0.85f, 0.26f, 0.08f);
                Poly(t, new[] { new Vector2(64, 72), new Vector2(55, 50), new Vector2(30, 40), new Vector2(30, 31), new Vector2(56, 39) }, wing);
                Poly(t, new[] { new Vector2(64, 72), new Vector2(73, 50), new Vector2(98, 40), new Vector2(98, 31), new Vector2(72, 39) }, wing);
                Poly(t, new[] { new Vector2(30, 36), new Vector2(30, 31), new Vector2(56, 39), new Vector2(54, 45) }, wingDark);
                Poly(t, new[] { new Vector2(98, 36), new Vector2(98, 31), new Vector2(72, 39), new Vector2(74, 45) }, wingDark);
                RectFill(t, 31, 32, 6, 15, new Color(0.22f, 0.28f, 0.31f));
                RectFill(t, 91, 32, 6, 15, new Color(0.22f, 0.28f, 0.31f));
                Poly(t, new[] { new Vector2(64, 98), new Vector2(53, 66), new Vector2(55, 38), new Vector2(73, 38), new Vector2(75, 66) }, new Color(0.70f, 0.92f, 0.95f));
                Poly(t, new[] { new Vector2(64, 98), new Vector2(75, 66), new Vector2(73, 38), new Vector2(64, 38) }, new Color(0.30f, 0.82f, 0.88f));
                Tri(t, new Vector2(60, 94), new Vector2(68, 94), new Vector2(64, 106), new Color(1f, 0.60f, 0f));
                Ellipse(t, 64, 77, 6, 11, new Color(0f, 0.53f, 0.82f));
                Ellipse(t, 62, 82, 3, 6, new Color(0.70f, 0.90f, 0.99f));
                Ellipse(t, 61.5f, 85, 1.3f, 2.6f, Color.white);
                sprShip = MakeSprite(t);
            }

            sprChickenA = MakeSprite(MakeChickenTex(128, 64, 64, 1f, 0, false));
            sprChickenB = MakeSprite(MakeChickenTex(128, 64, 64, 1f, 1, false));
            sprBoss = MakeSprite(MakeChickenTex(256, 128, 128, 2f, 0, true));

            {
                var t = NewTex(48, 64);
                Ellipse(t, 24, 32, 13, 19, new Color(0.95f, 0.61f, 0.07f));
                Ellipse(t, 22, 35, 10, 15, new Color(1f, 0.85f, 0.24f));
                Ellipse(t, 19, 39, 4, 7, new Color(1f, 1f, 0.92f));
                sprEgg = MakeSprite(t);
            }
            {
                var t = NewTex(24, 48);
                Ellipse(t, 12, 24, 5, 16, new Color(0.31f, 0.76f, 0.97f));
                Ellipse(t, 12, 26, 3.2f, 12, new Color(0.70f, 0.90f, 0.99f));
                Ellipse(t, 12, 30, 1.8f, 6, Color.white);
                sprBullet = MakeSprite(t);
            }
            {
                var t = NewTex(48, 80);
                var fin = new Color(0.90f, 0.29f, 0.10f);
                Poly(t, new[] { new Vector2(16, 50), new Vector2(8, 34), new Vector2(19, 34) }, fin);
                Poly(t, new[] { new Vector2(32, 50), new Vector2(40, 34), new Vector2(29, 34) }, fin);
                Poly(t, new[] { new Vector2(24, 70), new Vector2(32, 50), new Vector2(29, 38), new Vector2(19, 38), new Vector2(16, 50) }, new Color(1f, 0.44f, 0.26f));
                Tri(t, new Vector2(16, 60), new Vector2(32, 60), new Vector2(24, 70), new Color(1f, 0.88f, 0.51f));
                Ellipse(t, 24, 43, 5, 5, new Color(0.31f, 0.76f, 0.97f));
                Ellipse(t, 22.5f, 44, 1.8f, 1.8f, Color.white);
                RectFill(t, 17, 35, 14, 4, new Color(0.85f, 0.26f, 0.08f));
                sprMissile = MakeSprite(t);
            }
            {
                var t = NewTex(32, 48);
                Tri(t, new Vector2(7, 40), new Vector2(25, 40), new Vector2(16, 10), new Color(1f, 0.60f, 0f));
                Ellipse(t, 16, 30, 9, 16, new Color(1f, 0.60f, 0f));
                Tri(t, new Vector2(10, 41), new Vector2(22, 41), new Vector2(16, 20), new Color(1f, 0.85f, 0.24f));
                Ellipse(t, 16, 34, 6, 11, new Color(1f, 0.85f, 0.24f));
                Ellipse(t, 16, 37, 3, 6, new Color(1f, 0.98f, 0.77f));
                sprFlame = MakeSprite(t);
            }
            {
                var t = NewTex(48, 24);
                Ellipse(t, 24, 12, 18, 7, Color.white);
                Ellipse(t, 20, 14, 10, 3.5f, new Color(0.93f, 0.92f, 0.97f));
                LineStroke(t, new Vector2(8, 6), new Vector2(40, 18), 1.6f, new Color(0.59f, 0.55f, 0.75f));
                sprFeather = MakeSprite(t);
            }
            {
                var t = NewTex(48, 48);
                for (int y = 0; y < 48; y++)
                    for (int x = 0; x < 48; x++)
                    {
                        float d = Vector2.Distance(new Vector2(x, y), new Vector2(24, 24)) / 22f;
                        if (d < 1f) Pix(t, x, y, new Color(1f, 1f, 1f, (1f - d) * (1f - d)));
                    }
                sprSoft = MakeSprite(t);
            }
            {
                var t = NewTex(48, 48);
                var pink = new Color(1f, 0.37f, 0.54f);
                Ellipse(t, 15, 30, 10, 10, pink);
                Ellipse(t, 33, 30, 10, 10, pink);
                Poly(t, new[] { new Vector2(6, 31), new Vector2(42, 31), new Vector2(24, 8) }, pink);
                Ellipse(t, 14, 33, 3.5f, 3.5f, new Color(1f, 0.85f, 0.90f));
                sprHeart = MakeSprite(t);
            }
            var powerColors = new[]
            {
                new Color(1f, 0.28f, 0.34f), new Color(0.16f, 0.71f, 0.96f),
                new Color(1f, 0.65f, 0.15f), new Color(1f, 0.37f, 0.54f)
            };
            var powerLight = new[]
            {
                new Color(1f, 0.55f, 0.58f), new Color(0.45f, 0.85f, 1f),
                new Color(1f, 0.78f, 0.45f), new Color(1f, 0.62f, 0.72f)
            };
            for (int i = 0; i < 4; i++)
            {
                var t = NewTex(64, 64);
                Ellipse(t, 32, 32, 29, 29, Color.white);
                Ellipse(t, 32, 32, 24, 24, powerColors[i]);
                Ellipse(t, 24, 42, 10, 6, powerLight[i]);
                sprPower[i] = MakeSprite(t);
            }
            sprBg = MakeSprite(MakeBackgroundTex());
            var bgGo = SpawnSprite(sprBg, new Vector2(W * 0.5f, H * 0.5f),
                (W / 100f) / 5.12f, (H / 100f) / 5.12f, -10, Color.white);
            bgGo.name = "Background";
        }

        private Texture2D MakeChickenTex(int size, int cx, int cy, float s, int frame, bool bossVariant)
        {
            var t = NewTex(size, size);
            System.Func<float, float> X = o => cx + o * s;
            System.Func<float, float> Y = o => cy + o * s; // o موجب = أعلى
            var orange = new Color(1f, 0.60f, 0f);
            var red = new Color(0.94f, 0.17f, 0.24f);
            var white = Color.white;

            RectFill(t, X(-9) - 1.5f * s, Y(-32), 3f * s, 11f * s, orange);
            RectFill(t, X(6) - 1.5f * s, Y(-32), 3f * s, 11f * s, orange);
            RectFill(t, X(-13), Y(-33), 9f * s, 2.5f * s, orange);
            RectFill(t, X(4), Y(-33), 9f * s, 2.5f * s, orange);

            Ellipse(t, X(-13), Y(19), 5f * s, 11f * s, new Color(0.91f, 0.90f, 0.96f));
            Ellipse(t, X(13), Y(19), 5f * s, 11f * s, new Color(0.91f, 0.90f, 0.96f));
            Ellipse(t, X(0), Y(23), 5f * s, 12f * s, new Color(0.91f, 0.90f, 0.96f));

            float wingY = frame == 0 ? 3f : -9f;
            Ellipse(t, X(-23), Y(wingY), 14f * s, 7f * s, new Color(0.93f, 0.92f, 0.97f));
            Ellipse(t, X(23), Y(wingY), 14f * s, 7f * s, new Color(0.93f, 0.92f, 0.97f));
            Ellipse(t, X(-25), Y(wingY - 1f), 9f * s, 4f * s, new Color(0.81f, 0.79f, 0.91f));
            Ellipse(t, X(25), Y(wingY - 1f), 9f * s, 4f * s, new Color(0.81f, 0.79f, 0.91f));

            Ellipse(t, X(0), Y(-5), 23f * s, 27f * s, new Color(0.79f, 0.76f, 0.90f));
            Ellipse(t, X(0), Y(-4), 22f * s, 26f * s, white);
            Ellipse(t, X(7), Y(-12), 13f * s, 16f * s, new Color(0.88f, 0.86f, 0.95f));

            Ellipse(t, X(0), Y(16), 16.5f * s, 16.5f * s, new Color(0.79f, 0.76f, 0.90f));
            Ellipse(t, X(0), Y(17), 15.5f * s, 15.5f * s, white);

            if (bossVariant)
            {
                Poly(t, new[] {
                    new Vector2(X(-13), Y(30)), new Vector2(X(-13), Y(42)),
                    new Vector2(X(-6), Y(34)), new Vector2(X(0), Y(45)),
                    new Vector2(X(6), Y(34)), new Vector2(X(13), Y(42)),
                    new Vector2(X(13), Y(30)) }, new Color(1f, 0.85f, 0.24f));
                RectFill(t, X(-13), Y(28), 26f * s, 4f * s, new Color(0.95f, 0.77f, 0.06f));
                Ellipse(t, X(0), Y(37), 3f * s, 3f * s, red);
                LineStroke(t, new Vector2(X(-11), Y(26)), new Vector2(X(-2), Y(21)), 2.4f * s, new Color(0.78f, 0.16f, 0.16f));
                LineStroke(t, new Vector2(X(11), Y(26)), new Vector2(X(2), Y(21)), 2.4f * s, new Color(0.78f, 0.16f, 0.16f));
            }
            else
            {
                Ellipse(t, X(-8), Y(29), 6f * s, 6f * s, red);
                Ellipse(t, X(0), Y(33), 7f * s, 7f * s, red);
                Ellipse(t, X(8), Y(29), 6f * s, 6f * s, red);
            }

            Ellipse(t, X(-10), Y(9), 3.5f * s, 3f * s, new Color(1f, 0.78f, 0.84f));
            Ellipse(t, X(10), Y(9), 3.5f * s, 3f * s, new Color(1f, 0.78f, 0.84f));
            Ellipse(t, X(-6), Y(18), 2.4f * s, 2.4f * s, new Color(0.13f, 0.13f, 0.13f));
            Ellipse(t, X(6), Y(18), 2.4f * s, 2.4f * s, new Color(0.13f, 0.13f, 0.13f));
            Ellipse(t, X(-6.8f), Y(19), 0.9f * s, 0.9f * s, white);
            Ellipse(t, X(5.2f), Y(19), 0.9f * s, 0.9f * s, white);

            Tri(t, new Vector2(X(-5), Y(14)), new Vector2(X(5), Y(14)), new Vector2(X(0), Y(6)), orange);
            Tri(t, new Vector2(X(-3), Y(9)), new Vector2(X(3), Y(9)), new Vector2(X(0), Y(4.5f)), new Color(0.96f, 0.49f, 0f));
            Ellipse(t, X(0), Y(2), 4f * s, 6f * s, red);
            return t;
        }

        private Texture2D MakeBackgroundTex()
        {
            var t = NewTex(512, 512);
            var top = new Color(0.05f, 0.02f, 0.19f);
            var bottom = new Color(0.14f, 0.06f, 0.35f);
            for (int y = 0; y < 512; y++)
            {
                var c = Color.Lerp(bottom, top, (float)y / 511f); // y=0 أسفل الخريطة
                for (int x = 0; x < 512; x++) Pix(t, x, y, c);
            }
            Random.InitState(42);
            var palettes = new[]
            {
                new Color(0.49f, 0.30f, 1f), new Color(1f, 0.43f, 0.25f),
                new Color(0.25f, 0.71f, 1f)
            };
            for (int i = 0; i < 24; i++)
            {
                float cx = Random.Range(0f, 512f), cy = Random.Range(0f, 512f);
                float r = Random.Range(30f, 130f);
                Color baseCol = palettes[Random.Range(0, 3)];
                float maxA = Random.Range(0.05f, 0.11f);
                int x0 = Mathf.Max(0, Mathf.FloorToInt(cx - r));
                int x1 = Mathf.Min(511, Mathf.CeilToInt(cx + r));
                int y0 = Mathf.Max(0, Mathf.FloorToInt(cy - r));
                int y1 = Mathf.Min(511, Mathf.CeilToInt(cy + r));
                for (int y = y0; y <= y1; y++)
                    for (int x = x0; x <= x1; x++)
                    {
                        float d = Vector2.Distance(new Vector2(x, y), new Vector2(cx, cy)) / r;
                        if (d >= 1f) continue;
                        float a = maxA * Mathf.Pow(1f - d, 1.5f);
                        Color cur = t.GetPixel(x, y);
                        Pix(t, x, y, Color.Lerp(cur, baseCol, a));
                    }
            }
            for (int i = 0; i < 240; i++)
            {
                int x = Random.Range(0, 512), y = Random.Range(0, 512);
                Pix(t, x, y, new Color(1f, 1f, 1f, Random.Range(0.5f, 1f)));
                if (Random.value < 0.35f) Pix(t, x + 1, y, Color.white);
            }
            return t;
        }

        // ------------------ الصوت ------------------
        private static AudioClip MakeTone(string name, float f0, float f1, float dur, bool square)
        {
            int n = Mathf.RoundToInt(44100f * dur);
            var data = new float[n];
            float phase = 0f;
            for (int i = 0; i < n; i++)
            {
                float t = (float)i / n;
                float freq = Mathf.Lerp(f0, f1, t);
                phase += 2f * Mathf.PI * freq / 44100f;
                float v = square ? (Mathf.Sin(phase) >= 0f ? 1f : -1f) : Mathf.Sin(phase);
                data[i] = v * 0.5f * Mathf.Exp(-3f * t);
            }
            var clip = AudioClip.Create(name, n, 1, 44100, false);
            clip.SetData(data, 0);
            return clip;
        }

        private static AudioClip MakeNoise(string name, float dur)
        {
            int n = Mathf.RoundToInt(44100f * dur);
            var data = new float[n];
            float acc = 0f;
            for (int i = 0; i < n; i++)
            {
                float t = (float)i / n;
                float wht = Random.Range(-1f, 1f);
                acc = acc * 0.82f + wht * 0.18f;
                data[i] = acc * 2.2f * 0.6f * Mathf.Exp(-3.5f * t);
            }
            var clip = AudioClip.Create(name, n, 1, 44100, false);
            clip.SetData(data, 0);
            return clip;
        }

        private void PlayClip(AudioClip clip, float vol)
        {
            if (muted || audioSrc == null || clip == null) return;
            audioSrc.PlayOneShot(clip, vol);
        }

        // ------------------ إدارة الحالة والموجات ------------------
        private void ResetRun()
        {
            ClearEntities();
            score = 0; coins = 0; kills = 0; combo = 0; comboTimer = 0f;
            wave = 1; pendingWave = false; waveTimer = 0f; shake = 0f;
            bannerTimer = 0f; msgTimer = 0f;
            playerPos = PlayerStart();
            lives = 3; weapon = 0; shield = 0; missiles = 2;
            fireCd = 0f; missileCd = 0f; invuln = 0f; tilt = 0f;
            pointerActive = false;
            if (playerGo != null) playerGo.SetActive(true);
        }

        private void ClearEntities()
        {
            foreach (var c in chickens) if (c.go != null) Destroy(c.go);
            foreach (var b in bullets) if (b.go != null) Destroy(b.go);
            foreach (var e in eggs) if (e.go != null) Destroy(e.go);
            foreach (var m in missilesL) if (m.go != null) Destroy(m.go);
            foreach (var p in powers) if (p.go != null) Destroy(p.go);
            foreach (var p in particles) if (p.go != null) Destroy(p.go);
            chickens.Clear(); bullets.Clear(); eggs.Clear();
            missilesL.Clear(); powers.Clear(); particles.Clear();
        }

        private void StartGameCmd()
        {
            ResetRun();
            state = GameState.Playing;
            StartWave(1, false);
            PlayerPrefs.SetInt("HarbGames", PlayerPrefs.GetInt("HarbGames", 0) + 1);
        }

        private void ToMenuCmd()
        {
            ResetRun();
            state = GameState.Menu;
            StartWave(1, true);
        }

        private void PauseCmd()
        {
            if (state == GameState.Playing) state = GameState.Paused;
        }

        private void ResumeCmd()
        {
            if (state == GameState.Paused) state = GameState.Playing;
        }

        private void TogglePauseCmd()
        {
            if (state == GameState.Playing) state = GameState.Paused;
            else if (state == GameState.Paused) state = GameState.Playing;
        }

        private void ShowBanner(string text, string sub)
        {
            bannerText = text; bannerSub = sub; bannerTimer = 2.2f;
        }

        private void ShowMsg(string text)
        {
            msgText = text; msgTimer = 1.4f;
        }

        private void SpawnChicken(Vector2 pos, int hp, ChickenType type, float scaleF = 1f)
        {
            bool isBoss = type == ChickenType.Boss;
            Sprite spr = isBoss ? sprBoss : sprChickenA;
            float drawSize = 108f * scaleF;
            float texSize = isBoss ? 256f : 128f;
            var go = SpawnSprite(spr, pos, drawSize / texSize, drawSize / texSize, 1,
                isBoss ? new Color(1f, 0.88f, 0.88f) : Color.white);
            var c = new Chicken
            {
                go = go,
                sr = go.GetComponent<SpriteRenderer>(),
                pos = pos,
                basePos = pos,
                hp = hp,
                maxHp = hp,
                type = type,
                phase = Random.Range(0f, 6.2831f),
                fireT = Random.Range(1.2f, 3.2f),
                scaleF = scaleF,
                diveTimer = Random.Range(1.6f, 4.2f)
            };
            chickens.Add(c);
        }

        private void StartWave(int n, bool attract)
        {
            wave = n;
            foreach (var e in eggs) if (e.go != null) Destroy(e.go);
            foreach (var b in bullets) if (b.go != null) Destroy(b.go);
            foreach (var m in missilesL) if (m.go != null) Destroy(m.go);
            eggs.Clear(); bullets.Clear(); missilesL.Clear();
            pendingWave = false; waveTimer = 0f;

            int hpBonus = (n - 1) / 4;

            if (n % 5 == 0)
            {
                SpawnChicken(new Vector2(W * 0.5f, 132f), 110 + n * 16, ChickenType.Boss, 3.1f);
                if (!attract)
                {
                    ShowBanner("WARNING", "MOTHER HEN APPROACHES");
                    PlayClip(clipWarn, 0.8f);
                }
                return;
            }

            string name = "ROW FORMATION";
            int kind = (n - 1) % 4;
            if (kind == 0)
            {
                name = "ROW FORMATION";
                int count = Mathf.Min(8 + n / 2, 12);
                float gap = Mathf.Min(880f / count, 100f);
                float x0 = W * 0.5f - (count - 1) * gap * 0.5f;
                for (int i = 0; i < count; i++)
                    SpawnChicken(new Vector2(x0 + i * gap, 95f + (i % 2) * 26f), 3 + hpBonus, ChickenType.Row);
            }
            else if (kind == 1)
            {
                name = "V FORMATION";
                int count = 11;
                for (int i = 0; i < count; i++)
                {
                    int off = Mathf.Abs(i - (count - 1) / 2);
                    SpawnChicken(new Vector2(W * 0.5f + (i - (count - 1) / 2) * 72f, 190f - off * 34f), 3 + hpBonus, ChickenType.Vee);
                }
            }
            else if (kind == 2)
            {
                name = "DIVE COLUMNS";
                for (int i = 0; i < 5; i++)
                {
                    SpawnChicken(new Vector2(W * 0.28f, 90f + i * 52f), 4 + hpBonus, ChickenType.Dive);
                    SpawnChicken(new Vector2(W * 0.72f, 90f + i * 52f), 4 + hpBonus, ChickenType.Dive);
                }
            }
            else
            {
                name = "ORBIT SWARM";
                int count = 12;
                for (int i = 0; i < count; i++)
                {
                    float a = (i / (float)count) * 6.2831f;
                    SpawnChicken(new Vector2(W * 0.5f + Mathf.Cos(a) * 235f, 185f + Mathf.Sin(a) * 78f), 4 + hpBonus, ChickenType.Ellipse);
                    chickens[chickens.Count - 1].phase = a;
                }
            }

            if (!attract)
            {
                ShowBanner("WAVE " + n, name);
                PlayClip(clipPower, 0.5f);
            }
        }

        private Chicken FindBoss()
        {
            foreach (var c in chickens)
                if (!c.dead && c.type == ChickenType.Boss) return c;
            return null;
        }

        // ------------------ الأسلحة والبيض ------------------
        private void FireWeapons()
        {
            Vector2 muzzle = new Vector2(playerPos.x, playerPos.y - 22f);
            System.Action<float> straight = ox =>
            {
                SpawnBullet(new Vector2(muzzle.x + ox, muzzle.y), new Vector2(0f, -640f));
            };
            System.Action<float, float> angled = (ox, deg) =>
            {
                float a = deg * Mathf.Deg2Rad;
                SpawnBullet(new Vector2(muzzle.x + ox, muzzle.y - 4f),
                    new Vector2(Mathf.Sin(a) * 640f, -Mathf.Cos(a) * 640f));
            };

            switch (weapon)
            {
                case 0: straight(0f); break;
                case 1: straight(-13f); straight(13f); break;
                case 2: straight(0f); angled(-15f, -11f); angled(15f, 11f); break;
                case 3: straight(-11f); straight(11f); angled(-20f, -13f); angled(20f, 13f); break;
                default:
                    straight(0f); angled(-14f, -9f); angled(14f, 9f); angled(-24f, -18f); angled(24f, 18f);
                    break;
            }
            fireCd = Mathf.Max(0.09f, 0.17f - weapon * 0.013f);
            if (time - shootSfxT > 0.08f) { shootSfxT = time; PlayClip(clipShoot, 0.35f); }
        }

        private void SpawnBullet(Vector2 pos, Vector2 vel)
        {
            var go = SpawnSprite(sprBullet, pos, 1f, 40f / 48f, 2, Color.white);
            bullets.Add(new Bullet { go = go, pos = pos, vel = vel });
        }

        private void LaunchMissiles()
        {
            if (missiles <= 0 || missileCd > 0f) return;
            missileCd = 0.25f;
            SpawnMissile(new Vector2(playerPos.x - 26f, playerPos.y), new Vector2(-140f, -260f));
            if (weapon >= 3) SpawnMissile(new Vector2(playerPos.x + 26f, playerPos.y), new Vector2(140f, -260f));
            missiles--;
            PlayClip(clipShoot, 0.7f);
        }

        private void SpawnMissile(Vector2 pos, Vector2 vel)
        {
            var go = SpawnSprite(sprMissile, pos, 52f / 48f, 68f / 80f, 2, Color.white);
            missilesL.Add(new Missile { go = go, pos = pos, vel = vel, trail = 0f });
        }

        private void LayEgg(Chicken c, bool aimed, float mult = 1f)
        {
            float speed = (175f + wave * 7f) * mult;
            Vector2 vel = new Vector2(Random.Range(-25f, 25f), speed);
            if (aimed)
            {
                Vector2 d = playerPos - c.pos;
                float len = d.magnitude;
                if (len > 0.001f) vel = d * (speed / len);
            }
            SpawnEgg(new Vector2(c.pos.x, c.pos.y + 24f * c.scaleF), vel, 11f);
        }

        private void SpawnEgg(Vector2 pos, Vector2 vel, float radius)
        {
            float s = radius / 11f;
            var go = SpawnSprite(sprEgg, pos, 44f * s / 48f, 58f * s / 64f, 0, Color.white);
            eggs.Add(new Egg
            {
                go = go, pos = pos, vel = vel, r = radius,
                rot = Random.Range(0f, 6.28f), vr = Random.Range(-3f, 3f)
            });
        }

        // ------------------ الجسيمات ------------------
        private void BurstFeathers(Vector2 pos, int count, bool boss)
        {
            for (int i = 0; i < count; i++)
            {
                float size = Random.Range(6f, boss ? 17f : 11f);
                SpawnParticle(0, new Vector2(pos.x + Random.Range(-14f, 14f), pos.y + Random.Range(-10f, 10f)),
                    new Vector2(Random.Range(-120f, 120f), Random.Range(-90f, 60f)),
                    Random.Range(0.9f, 1.9f), size, Color.white, Random.Range(0f, 6.28f), Random.Range(-4f, 4f));
            }
        }

        private void BurstSparks(Vector2 pos, int count, Color tint)
        {
            for (int i = 0; i < count; i++)
            {
                float a = Random.Range(0f, 6.2831f);
                float sp = Random.Range(60f, 220f);
                SpawnParticle(1, pos, new Vector2(Mathf.Cos(a) * sp, Mathf.Sin(a) * sp),
                    Random.Range(0.3f, 0.8f), Random.Range(2f, 5f), tint, 0f, 0f);
            }
        }

        private void ExplosionAt(Vector2 pos, bool big)
        {
            BurstSparks(pos, big ? 38 : 18, new Color(1f, 0.62f, 0.25f));
            BurstSparks(pos, big ? 16 : 8, new Color(1f, 0.85f, 0.25f));
            BurstFeathers(pos, big ? 22 : 10, false);
        }

        private void SpawnParticle(int kind, Vector2 pos, Vector2 vel, float life,
            float size, Color tint, float rot, float vr)
        {
            Sprite spr = kind == 0 ? sprFeather : sprSoft;
            Vector3 sc = kind == 0
                ? new Vector3(size * 3.2f / 48f, size * 1.6f / 24f, 1f)
                : new Vector3(size * 4f / 48f, size * 4f / 48f, 1f);
            var go = SpawnSprite(spr, pos, sc.x, sc.y, 5, tint);
            var sr = go.GetComponent<SpriteRenderer>();
            particles.Add(new Particle
            {
                go = go, sr = sr, pos = pos, vel = vel, life = life, maxLife = life,
                kind = kind, tint = tint, rot = rot, vr = vr, baseScale = sc
            });
        }

        private void UpdateParticles(float dt)
        {
            for (int i = particles.Count - 1; i >= 0; i--)
            {
                var p = particles[i];
                p.life -= dt;
                if (p.life <= 0f || p.go == null)
                {
                    if (p.go != null) Destroy(p.go);
                    particles.RemoveAt(i);
                    continue;
                }
                if (p.kind == 0)
                {
                    p.vel.y += 170f * dt;
                    p.vel.x *= Mathf.Pow(0.985f, dt * 60f);
                    p.pos.x += p.vel.x * dt + Mathf.Sin(time * 6f + p.rot) * 30f * dt;
                    p.pos.y += p.vel.y * dt;
                }
                else if (p.kind == 1)
                {
                    p.pos += p.vel * dt;
                    p.vel.y += 260f * dt;
                }
                else
                {
                    p.pos += p.vel * dt;
                    p.vel.y -= 40f * dt;
                }
                p.rot += p.vr * dt;
                float fade = Mathf.Clamp01(p.life / Mathf.Max(p.maxLife, 0.001f));
                Color c = p.tint; c.a = p.tint.a * fade;
                if (p.sr != null) p.sr.color = c;
                Sync(p.go, p.pos, -p.rot * Mathf.Rad2Deg);
            }
        }

        // ------------------ الضرر والقوى ------------------
        private void DamageChicken(Chicken c, int dmg)
        {
            if (c.dead) return;
            c.hp -= dmg;
            c.hitFlash = 0.09f;
            if (c.hp <= 0) KillChicken(c, true);
            else PlayClip(clipShoot, 0.4f);
        }

        private void KillChicken(Chicken c, bool award)
        {
            if (c.dead) return;
            c.dead = true;
            bool boss = c.type == ChickenType.Boss;
            BurstFeathers(c.pos, boss ? 55 : 12, boss);
            BurstSparks(c.pos, boss ? 42 : 14, new Color(1f, 0.62f, 0.25f));
            if (boss)
            {
                shake = Mathf.Max(shake, 14f);
                PlayClip(clipBoom, 1f);
                DropPower(new Vector2(c.pos.x - 44f, c.pos.y));
                DropPower(new Vector2(c.pos.x + 44f, c.pos.y));
                ShowMsg("MOTHER HEN DOWN!");
            }
            else
            {
                PlayClip(clipBoom, 0.55f);
                if (Random.value < 0.17f) DropPower(c.pos);
            }
            if (award)
            {
                kills++;
                combo++;
                comboTimer = 3f;
                int mult = Mathf.Clamp(combo, 1, 5);
                score += (boss ? 5000 : 100) * mult;
                coins += boss ? 50 : 2;
                if (combo == 5 || combo == 10 || combo == 20)
                    ShowMsg("COMBO X" + mult);
            }
        }

        private void DropPower(Vector2 pos)
        {
            float r = Random.value;
            PowerKind kind = PowerKind.Weapon;
            if (r >= 0.86f) kind = PowerKind.Life;
            else if (r >= 0.68f) kind = PowerKind.Missile;
            else if (r >= 0.45f) kind = PowerKind.Shield;
            if (kind == PowerKind.Life && lives >= 5) kind = PowerKind.Weapon;
            var go = SpawnSprite(sprPower[(int)kind], pos, 52f / 64f, 52f / 64f, -1, Color.white);
            powers.Add(new Power { go = go, pos = pos, kind = kind, phase = Random.Range(0f, 6.28f) });
        }

        private void ApplyPower(PowerKind kind)
        {
            string text = "";
            switch (kind)
            {
                case PowerKind.Weapon:
                    weapon = Mathf.Min(5, weapon + 1); text = "WEAPON UP!"; break;
                case PowerKind.Shield:
                    shield = Mathf.Min(2, shield + 1); text = "SHIELD UP!"; break;
                case PowerKind.Missile:
                    missiles = Mathf.Min(9, missiles + 2); text = "+2 MISSILES"; break;
                case PowerKind.Life:
                    lives = Mathf.Min(5, lives + 1); text = "EXTRA LIFE!"; break;
            }
            ShowMsg(text);
            PlayClip(clipPower, 0.8f);
        }

        private void HitPlayer()
        {
            if (state != GameState.Playing || invuln > 0f) return;
            if (shield > 0)
            {
                shield--;
                invuln = 0.7f;
                BurstSparks(playerPos, 10, new Color(0.35f, 0.80f, 1f));
                ShowMsg("SHIELD!");
                PlayClip(clipPower, 0.5f);
                return;
            }
            lives--;
            weapon = Mathf.Max(0, weapon - 2);
            invuln = 2.2f;
            shake = Mathf.Max(shake, 11f);
            ExplosionAt(playerPos, false);
            ShowMsg("HIT!");
            PlayClip(clipBoom, 0.9f);
            if (lives <= 0)
            {
                ExplosionAt(playerPos, true);
                PlayClip(clipBoom, 1f);
                if (playerGo != null) playerGo.SetActive(false);
                if (flameGo != null) flameGo.SetActive(false);
                if (shieldGo != null) shieldGo.SetActive(false);
                state = GameState.GameOver;
                if (score > PlayerPrefs.GetInt("HarbBest", 0))
                    PlayerPrefs.SetInt("HarbBest", score);
                PlayerPrefs.Save();
            }
        }

        private void GameOverCleanup()
        {
            foreach (var b in bullets) if (b.go != null) Destroy(b.go);
            foreach (var e in eggs) if (e.go != null) Destroy(e.go);
            foreach (var m in missilesL) if (m.go != null) Destroy(m.go);
            bullets.Clear(); eggs.Clear(); missilesL.Clear();
        }

        // ------------------ حركة الدجاج ------------------
        private void MoveChickens(float dt)
        {
            bool activePlay = state == GameState.Playing;
            foreach (var c in chickens)
            {
                if (c.dead) continue;
                if (c.hitFlash > 0f) c.hitFlash -= dt;
                bool enraged = c.type == ChickenType.Boss && c.maxHp > 0 &&
                               (float)c.hp < 0.3f * c.maxHp;
                float freq = enraged ? 1.45f : 1f;

                switch (c.type)
                {
                    case ChickenType.Row:
                    case ChickenType.Vee:
                        c.pos.x = c.basePos.x + Mathf.Sin(time * 0.9f * freq + c.phase) * 62f;
                        c.pos.y = c.basePos.y + Mathf.Sin(time * 1.35f * freq + c.phase) * 13f;
                        break;
                    case ChickenType.Ellipse:
                        {
                            float a = c.phase + time * 0.75f;
                            c.pos.x = W * 0.5f + Mathf.Cos(a) * 235f;
                            c.pos.y = 185f + Mathf.Sin(a) * 78f;
                            break;
                        }
                    case ChickenType.Dive:
                        {
                            float formX = c.basePos.x + Mathf.Sin(time * 0.9f + c.phase) * 40f;
                            float formY = c.basePos.y + Mathf.Sin(time * 1.3f + c.phase) * 10f;
                            if (!activePlay || c.diveMode == 0)
                            {
                                c.pos = new Vector2(formX, formY);
                                if (activePlay)
                                {
                                    c.diveTimer -= dt;
                                    if (c.diveTimer <= 0f)
                                    {
                                        c.diveMode = 1;
                                        c.diveTimer = 2.4f;
                                        Vector2 d = playerPos - c.pos;
                                        float len = d.magnitude;
                                        if (len > 0.001f) c.diveVel = d * (300f / len);
                                        BurstFeathers(new Vector2(c.pos.x, c.pos.y + 18f), 3, false);
                                    }
                                }
                            }
                            else if (c.diveMode == 1)
                            {
                                Vector2 d = playerPos - c.pos;
                                float len = d.magnitude;
                                if (len > 0.001f)
                                    c.diveVel = Vector2.Lerp(c.diveVel, d * (310f / len), Mathf.Min(1f, 1.6f * dt));
                                c.pos += c.diveVel * dt;
                                c.diveTimer -= dt;
                                if (c.pos.y > H + 50f || c.diveTimer <= 0f) c.diveMode = 2;
                            }
                            else
                            {
                                Vector2 d = new Vector2(formX, formY) - c.pos;
                                float len = d.magnitude;
                                if (len < 14f) { c.diveMode = 0; c.diveTimer = Random.Range(2.2f, 4.2f); }
                                else c.pos += d * (300f * dt / len);
                            }
                            break;
                        }
                    case ChickenType.Boss:
                        c.pos.x = W * 0.5f + Mathf.Sin(time * 0.55f * freq) * 225f;
                        c.pos.y = 132f + Mathf.Sin(time * 0.9f * freq) * 28f;
                        break;
                }

                // الإطار والتوهج
                bool isBoss = c.type == ChickenType.Boss;
                if (!isBoss)
                {
                    int frame = ((int)(time * 9f + c.phase * 3f) % 2 == 0) ? 0 : 1;
                    Sprite want = frame == 0 ? sprChickenA : sprChickenB;
                    if (c.sr != null && c.sr.sprite != want) c.sr.sprite = want;
                }
                if (c.sr != null)
                {
                    if (c.hitFlash > 0f) c.sr.color = new Color(1f, 0.55f, 0.55f, 1f);
                    else if (enraged)
                    {
                        float pulse = 0.9f + 0.1f * Mathf.Sin(time * 10f);
                        c.sr.color = new Color(1f, pulse, pulse, 1f);
                    }
                    else c.sr.color = isBoss ? new Color(1f, 0.88f, 0.88f, 1f) : Color.white;
                }
                if (c.go != null) Sync(c.go, c.pos, 0f);
            }
        }

        private void ChickenWeapons(float dt)
        {
            float diff = Mathf.Min(1f + (wave - 1) * 0.07f, 1.85f);

            foreach (var c in chickens)
            {
                if (c.dead || c.type != ChickenType.Boss) continue;
                bool enraged = c.maxHp > 0 && (float)c.hp < 0.3f * c.maxHp;
                float rate = enraged ? 1.4f : 1f;

                c.barrageT -= dt * rate;
                if (c.barrageT <= 0f)
                {
                    c.barrageT = Random.Range(1.5f, 2.2f) / diff;
                    for (int k = -2; k <= 2; k++)
                    {
                        float a = k * 0.24f;
                        SpawnEgg(new Vector2(c.pos.x + k * 26f, c.pos.y + 58f),
                            new Vector2(Mathf.Sin(a) * 215f, Mathf.Cos(a) * 215f), 12f);
                    }
                }

                c.summonT -= dt;
                if (c.summonT <= 0f)
                {
                    c.summonT = Random.Range(6.5f, 9f);
                    int helpers = 0;
                    foreach (var o in chickens)
                        if (!o.dead && o.type != ChickenType.Boss) helpers++;
                    if (helpers < 4)
                    {
                        SpawnChicken(new Vector2(c.pos.x - 120f, c.pos.y + 70f), 3 + wave / 5, ChickenType.Row);
                        SpawnChicken(new Vector2(c.pos.x + 120f, c.pos.y + 70f), 3 + wave / 5, ChickenType.Row);
                        ShowMsg("CHICKS!");
                    }
                }
            }

            foreach (var c in chickens)
            {
                if (c.dead) continue;
                if (c.pos.y > playerPos.y - 40f) continue;
                c.fireT -= dt;
                if (c.fireT <= 0f)
                {
                    if (c.type == ChickenType.Boss)
                    {
                        c.fireT = Random.Range(0.9f, 1.6f) / diff;
                        LayEgg(c, true, 1.15f);
                    }
                    else
                    {
                        c.fireT = Random.Range(1.6f, 3.6f) / diff;
                        if (Random.value < 0.72f) LayEgg(c, Random.value < 0.45f, 1f);
                    }
                }
            }
        }

        // ------------------ الحلقة الرئيسية ------------------
        private void Update()
        {
            float dt = Mathf.Min(Time.deltaTime, 0.05f);

            if (Input.GetKeyDown(KeyCode.M))
            {
                muted = !muted;
                ShowMsg(muted ? "SOUND OFF" : "SOUND ON");
            }

            if (state == GameState.Paused)
            {
                if (Input.GetKeyDown(KeyCode.P) || Input.GetKeyDown(KeyCode.Escape)) ResumeCmd();
                return;
            }

            time += dt;
            if (bannerTimer > 0f) bannerTimer -= dt;
            if (msgTimer > 0f) msgTimer -= dt;
            if (shake > 0f) shake = Mathf.Max(0f, shake - 30f * dt);
            ApplyCameraShake();

            UpdateParticles(dt);

            if (state == GameState.Menu || state == GameState.GameOver)
            {
                MoveChickens(dt);
                SyncPlayerVisuals(dt);
                return;
            }

            // ===== Playing =====
            if (Input.GetKeyDown(KeyCode.P) || Input.GetKeyDown(KeyCode.Escape)) { PauseCmd(); return; }
            if (Input.GetKeyDown(KeyCode.X)) LaunchMissiles();
            HandlePointerTap();
            if (invuln > 0f) invuln -= dt;
            if (missileCd > 0f) missileCd -= dt;

            MovePlayer(dt);

            fireCd -= dt;
            if (fireCd <= 0f) FireWeapons();

            UpdateMissiles(dt);
            MoveChickens(dt);
            ChickenWeapons(dt);
            MoveProjectiles(dt);
            HandleCollisions();

            if (state != GameState.Playing) { GameOverCleanup(); return; }

            // تنظيف الموتى
            CleanupDead();

            if (comboTimer > 0f) { comboTimer -= dt; if (comboTimer <= 0f) combo = 0; }

            if (chickens.Count == 0)
            {
                if (!pendingWave)
                {
                    pendingWave = true;
                    waveTimer = 1.8f;
                    score += 1000;
                    coins += 10;
                    ShowBanner("WAVE CLEAR", "+1000 BONUS");
                    PlayClip(clipPower, 0.7f);
                }
                else
                {
                    waveTimer -= dt;
                    if (waveTimer <= 0f) StartWave(wave + 1, false);
                }
            }

            SyncPlayerVisuals(dt);
        }

        private void ApplyCameraShake()
        {
            if (cam == null) return;
            float sx = shake > 0f ? Mathf.Sin(time * 127.1f) * shake * 0.006f : 0f;
            float sy = shake > 0f ? Mathf.Cos(time * 141.7f) * shake * 0.0045f : 0f;
            cam.transform.position = new Vector3(sx, sy, -10f);
        }

        private void MovePlayer(float dt)
        {
            float ax = Input.GetAxisRaw("Horizontal");
            float ay = Input.GetAxisRaw("Vertical"); // W/S أو الأسهم: للأعلى موجب
            bool keyboard = Mathf.Abs(ax) > 0.01f || Mathf.Abs(ay) > 0.01f;

            if (keyboard)
            {
                pointerActive = false;
                Vector2 dir = new Vector2(ax, -ay); // y منطقي للأسفل
                if (dir.sqrMagnitude > 1f) dir.Normalize();
                playerPos += dir * (440f * dt);
                tilt = ax * 0.25f;
            }
            else
            {
                // مؤشر: لمس أو ماوس (الماوس يتبع الحركة مباشرة كتجربة سطح مكتب مريحة)
                bool hasTouch = Input.touchCount > 0;
                Vector3 mp = hasTouch ? (Vector3)Input.GetTouch(0).position : Input.mousePosition;
                bool mouseMoved = mp != lastMouse;
                lastMouse = mp;
                bool pointerDown = hasTouch || Input.GetMouseButton(0);

                if (pointerDown || mouseMoved)
                {
                    pointerActive = true;
                    pointerTarget = PointerToLogical(mp);
                    pointerTarget.x = Mathf.Clamp(pointerTarget.x, 0f, W);
                    pointerTarget.y = Mathf.Clamp(pointerTarget.y, 0f, H);
                }

                if (pointerActive)
                {
                    Vector2 d = pointerTarget - playerPos;
                    tilt = Mathf.Clamp(d.x * 0.0018f, -0.28f, 0.28f);
                    float k = Mathf.Min(1f, 17f * dt);
                    playerPos += d * k;
                }
                else tilt *= 0.82f;
            }

            playerPos.x = Mathf.Clamp(playerPos.x, 32f, W - 32f);
            playerPos.y = Mathf.Clamp(playerPos.y, 90f, H - 34f);
        }

        private void HandlePointerTap()
        {
            bool down = Input.touchCount > 0 || Input.GetMouseButton(0);
            Vector2 pos = Vector2.zero;
            bool hasPos = false;
            if (Input.touchCount > 0) { pos = Input.GetTouch(0).position; hasPos = true; }
            else if (Input.GetMouseButtonDown(0) || Input.GetMouseButtonUp(0)) { pos = Input.mousePosition; hasPos = true; }

            if (down && !prevPointerDown)
            {
                tapDownTime = time;
                tapDownPos = hasPos ? PointerToLogical(pos) : playerPos;
            }
            if (!down && prevPointerDown && hasPos)
            {
                Vector2 upPos = PointerToLogical(pos);
                float dur = time - tapDownTime;
                float moved = Vector2.Distance(upPos, tapDownPos);
                if (dur <= 0.25f && moved <= 60f)
                {
                    if (time - lastTapTime <= 0.3f && Vector2.Distance(upPos, lastTapPos) <= 60f)
                    {
                        LaunchMissiles();
                        lastTapTime = -10f;
                    }
                    else
                    {
                        lastTapTime = time;
                        lastTapPos = upPos;
                    }
                }
            }
            prevPointerDown = down;
        }

        private void UpdateMissiles(float dt)
        {
            foreach (var m in missilesL)
            {
                Chicken best = null;
                float bestD = float.MaxValue;
                foreach (var c in chickens)
                {
                    if (c.dead) continue;
                    float d = (c.pos - m.pos).sqrMagnitude;
                    if (d < bestD) { bestD = d; best = c; }
                }
                if (best != null)
                {
                    Vector2 d = best.pos - m.pos;
                    float len = d.magnitude;
                    if (len > 0.001f)
                    {
                        Vector2 desired = d * (540f / len);
                        m.vel = Vector2.Lerp(m.vel, desired, Mathf.Min(1f, 6f * dt));
                    }
                }
                m.pos += m.vel * dt;
                m.trail -= dt;
                if (m.trail <= 0f)
                {
                    m.trail = 0.03f;
                    SpawnParticle(2, new Vector2(m.pos.x, m.pos.y + 7f),
                        new Vector2(Random.Range(-16f, 16f), Random.Range(20f, 70f)),
                        0.35f, Random.Range(4f, 8f), new Color(1f, 0.65f, 0.4f, 0.8f), 0f, 0f);
                }
                Sync(m.go, m.pos, RotForVelocity(m.vel));
            }
        }

        private void MoveProjectiles(float dt)
        {
            foreach (var b in bullets)
            {
                b.pos += b.vel * dt;
                Sync(b.go, b.pos, RotForVelocity(b.vel));
            }
            foreach (var e in eggs)
            {
                e.pos += e.vel * dt;
                e.rot += e.vr * dt;
                Sync(e.go, e.pos, -e.rot * Mathf.Rad2Deg);
            }
            foreach (var p in powers)
            {
                p.pos.y += 95f * dt;
                p.pos.x += Mathf.Sin(time * 3f + p.phase) * 22f * dt;
                float pulse = 1f + Mathf.Sin(time * 6f + p.phase) * 0.1f;
                float sc = 52f * pulse / 64f;
                p.go.transform.localScale = new Vector3(sc, sc, 1f);
                Sync(p.go, p.pos, -Mathf.Sin(time * 4f + p.phase) * 0.18f * Mathf.Rad2Deg);
            }
        }

        private void HandleCollisions()
        {
            // صواريخ × دجاج
            foreach (var m in missilesL)
            {
                foreach (var c in chickens)
                {
                    if (c.dead) continue;
                    if (Vector2.Distance(m.pos, c.pos) < 27f * c.scaleF + m.go.transform.localScale.x * 24f)
                    {
                        DamageChicken(c, 3);
                        ExplosionAt(m.pos, false);
                        PlayClip(clipBoom, 0.6f);
                        Destroy(m.go);
                        m.go = null;
                        break;
                    }
                }
            }
            missilesL.RemoveAll(m => m.go == null);

            // رصاص × دجاج
            foreach (var b in bullets)
            {
                if (b.go == null) continue;
                foreach (var c in chickens)
                {
                    if (c.dead) continue;
                    if (Vector2.Distance(b.pos, c.pos) < 26f * c.scaleF + b.r)
                    {
                        DamageChicken(c, 1);
                        Destroy(b.go);
                        b.go = null;
                        break;
                    }
                }
            }
            bullets.RemoveAll(b => b.go == null);

            // بيض × لاعب
            for (int i = eggs.Count - 1; i >= 0; i--)
            {
                var e = eggs[i];
                if (Vector2.Distance(e.pos, playerPos) < e.r + 24f - 4f)
                {
                    Destroy(e.go);
                    eggs.RemoveAt(i);
                    HitPlayer();
                    if (state != GameState.Playing) return;
                }
            }

            // دجاج × لاعب
            foreach (var c in chickens)
            {
                if (c.dead) continue;
                if (Vector2.Distance(c.pos, playerPos) < 25f * c.scaleF + 24f - 6f)
                {
                    if (c.type != ChickenType.Boss) KillChicken(c, false);
                    HitPlayer();
                    if (state != GameState.Playing) return;
                }
            }

            // قوى × لاعب
            for (int i = powers.Count - 1; i >= 0; i--)
            {
                var p = powers[i];
                if (Vector2.Distance(p.pos, playerPos) < 20f + 28f)
                {
                    ApplyPower(p.kind);
                    Destroy(p.go);
                    powers.RemoveAt(i);
                }
            }

            // خارج الشاشة
            bullets.RemoveAll(b => { if (b.pos.y < -20f || b.pos.x < -20f || b.pos.x > W + 20f) { Destroy(b.go); return true; } return false; });
            eggs.RemoveAll(e => { if (e.pos.y > H + 24f || e.pos.x < -24f || e.pos.x > W + 24f) { Destroy(e.go); return true; } return false; });
            missilesL.RemoveAll(m => { if (m.pos.y < -30f || m.pos.x < -30f || m.pos.x > W + 30f || m.pos.y > H + 30f) { Destroy(m.go); return true; } return false; });
            powers.RemoveAll(p => { if (p.pos.y > H + 24f) { Destroy(p.go); return true; } return false; });
        }

        private void CleanupDead()
        {
            for (int i = chickens.Count - 1; i >= 0; i--)
            {
                if (chickens[i].dead)
                {
                    if (chickens[i].go != null) Destroy(chickens[i].go);
                    chickens.RemoveAt(i);
                }
            }
        }

        private void SyncPlayerVisuals(float dt)
        {
            if (playerGo == null) return;
            bool visible = state != GameState.GameOver;
            playerGo.SetActive(visible);
            if (flameGo != null) flameGo.SetActive(visible);
            if (!visible) return;

            if (invuln > 0f && state == GameState.Playing && ((int)(time * 12f) % 2 == 0))
            {
                var sr = playerGo.GetComponent<SpriteRenderer>();
                if (sr != null) sr.color = new Color(1f, 1f, 1f, 0.35f);
            }
            else
            {
                var sr = playerGo.GetComponent<SpriteRenderer>();
                if (sr != null) sr.color = Color.white;
            }

            Sync(playerGo, playerPos, -tilt * Mathf.Rad2Deg);

            if (flameGo != null)
            {
                float flameH = 52f + Mathf.Sin(time * 31f) * 8f;
                flameGo.transform.localScale = new Vector3(38f / 32f, flameH / 48f, 1f);
                Vector2 fp = new Vector2(playerPos.x, playerPos.y + 16f + flameH * 0.32f);
                Sync(flameGo, fp, -tilt * Mathf.Rad2Deg);
            }

            if (shieldGo != null)
            {
                shieldGo.SetActive(shield > 0);
                if (shield > 0)
                {
                    float pulse = 1f + Mathf.Sin(time * 6f) * 0.06f;
                    float sc = 150f * pulse / 48f;
                    shieldGo.transform.localScale = new Vector3(sc, sc, 1f);
                    Sync(shieldGo, playerPos, 0f);
                }
            }
        }

        // ------------------ الواجهة (OnGUI) ------------------
        private static GUIStyle Style(float size, Color color, TextAnchor align = TextAnchor.MiddleLeft)
        {
            return new GUIStyle(GUI.skin.label)
            {
                fontSize = Mathf.RoundToInt(size),
                fontStyle = FontStyle.Bold,
                alignment = align,
                normal = new GUIStyleState { textColor = color }
            };
        }

        private void OnGUI()
        {
            float sw = Screen.width, sh = Screen.height;
            var gold = new Color(1f, 0.85f, 0.25f);

            if (state == GameState.Playing || state == GameState.Paused)
            {
                GUI.Label(new Rect(12, 10, 340, 28), "SCORE " + score.ToString("D7"), Style(20, gold));
                GUI.Label(new Rect(12, 36, 340, 24), "COINS " + coins, Style(15, Color.white));

                Chicken boss = FindBoss();
                if (boss != null)
                {
                    GUI.Label(new Rect(sw * 0.5f - 150, 6, 300, 22), "MOTHER HEN",
                        Style(15, new Color(1f, 0.45f, 0.65f), TextAnchor.MiddleCenter));
                    float bw = Mathf.Min(520f, sw * 0.62f);
                    float bx = sw * 0.5f - bw * 0.5f;
                    GUI.Box(new Rect(bx - 3, 31, bw + 6, 18), "");
                    GUI.color = new Color(0.92f, 0.22f, 0.22f);
                    float ratio = boss.maxHp > 0 ? Mathf.Clamp01((float)boss.hp / boss.maxHp) : 0f;
                    if (ratio > 0f) GUI.Box(new Rect(bx, 34, bw * ratio, 12), "");
                    GUI.color = Color.white;
                }
                else
                {
                    GUI.Label(new Rect(sw * 0.5f - 150, 10, 300, 28), "WAVE " + wave,
                        Style(20, Color.white, TextAnchor.MiddleCenter));
                }

                string hearts = "";
                for (int i = 0; i < lives; i++) hearts += "♥";
                GUI.Label(new Rect(sw - 220, 10, 208, 28), hearts, Style(20, new Color(1f, 0.42f, 0.50f), TextAnchor.MiddleRight));
                GUI.Label(new Rect(sw - 220, 38, 208, 22), "WEAPON " + (weapon + 1), Style(15, new Color(0.4f, 0.85f, 1f), TextAnchor.MiddleRight));
                GUI.Label(new Rect(sw - 220, 60, 208, 22), "MISSILES " + missiles, Style(15, new Color(1f, 0.62f, 0.25f), TextAnchor.MiddleRight));

                if (combo >= 2)
                    GUI.Label(new Rect(sw * 0.5f - 150, 82, 300, 26), "COMBO X" + Mathf.Min(combo, 5),
                        Style(19, new Color(1f, 0.62f, 0.25f), TextAnchor.MiddleCenter));
                if (msgTimer > 0f && msgText.Length > 0)
                    GUI.Label(new Rect(sw * 0.5f - 200, 104, 400, 26), msgText,
                        Style(19, gold, TextAnchor.MiddleCenter));

                if (state == GameState.Playing)
                {
                    if (GUI.Button(new Rect(sw - 64, 92, 52, 40), "II"))
                    {
                        PlayClip(clipClick, 0.8f);
                        PauseCmd();
                    }
                    if (GUI.Button(new Rect(sw - 84, sh - 84, 72, 72), "MSL"))
                    {
                        PlayClip(clipClick, 0.8f);
                        LaunchMissiles();
                    }
                    GUI.Label(new Rect(12, sh - 30, 460, 22),
                        "Drag ship to move - Double-tap / X = Missile - P = Pause",
                        Style(13, new Color(0.85f, 0.80f, 1f)));
                }
            }

            if (bannerTimer > 0f && state == GameState.Playing)
            {
                float a = bannerTimer > 1.9f
                    ? Mathf.Clamp01((2.2f - bannerTimer) / 0.3f)
                    : Mathf.Clamp01(bannerTimer / 0.6f);
                var c1 = gold; c1.a = a;
                GUI.Label(new Rect(0, sh * 0.30f, sw, 56), bannerText,
                    Style(44, c1, TextAnchor.MiddleCenter));
                if (bannerSub.Length > 0)
                {
                    var c2 = Color.white; c2.a = a;
                    GUI.Label(new Rect(0, sh * 0.30f + 52, sw, 28), bannerSub,
                        Style(19, c2, TextAnchor.MiddleCenter));
                }
            }

            // زر الصوت (دائماً)
            if (GUI.Button(new Rect(sw - 58, sh - 42, 46, 32), muted ? "OFF" : "ON"))
            {
                muted = !muted;
                if (!muted) PlayClip(clipClick, 0.8f);
            }

            if (state == GameState.Menu)
            {
                float pw = 360f, ph = 250f;
                var r = new Rect(sw * 0.5f - pw * 0.5f, sh * 0.5f - ph * 0.5f, pw, ph);
                GUI.Box(r, "");
                GUI.Label(new Rect(r.x, r.y + 16, pw, 48), "HARBE LFARAKH",
                    Style(34, gold, TextAnchor.MiddleCenter));
                GUI.Label(new Rect(r.x, r.y + 62, pw, 24), "SPACE DEFENSE",
                    Style(15, new Color(0.70f, 0.61f, 1f), TextAnchor.MiddleCenter));
                GUI.Label(new Rect(r.x + 24, r.y + 96, pw - 48, 44),
                    "A chicken swarm is egg-bombing Earth...\nthe last ship is yours!",
                    Style(15, Color.white, TextAnchor.MiddleCenter));
                if (GUI.Button(new Rect(r.x + pw * 0.5f - 110, r.y + 148, 220, 44), "START BATTLE"))
                {
                    PlayClip(clipClick, 0.8f);
                    StartGameCmd();
                }
                int best = PlayerPrefs.GetInt("HarbBest", 0);
                GUI.Label(new Rect(r.x, r.y + 202, pw, 24),
                    best > 0 ? "BEST: " + best : "Set your first record!",
                    Style(15, gold, TextAnchor.MiddleCenter));
            }
            else if (state == GameState.Paused)
            {
                float pw = 320f, ph = 190f;
                var r = new Rect(sw * 0.5f - pw * 0.5f, sh * 0.5f - ph * 0.5f, pw, ph);
                GUI.Box(r, "");
                GUI.Label(new Rect(r.x, r.y + 14, pw, 36), "PAUSED",
                    Style(28, new Color(0.70f, 0.61f, 1f), TextAnchor.MiddleCenter));
                if (GUI.Button(new Rect(r.x + pw * 0.5f - 100, r.y + 62, 200, 40), "RESUME"))
                {
                    PlayClip(clipClick, 0.8f);
                    ResumeCmd();
                }
                if (GUI.Button(new Rect(r.x + pw * 0.5f - 100, r.y + 112, 200, 40), "MAIN MENU"))
                {
                    PlayClip(clipClick, 0.8f);
                    ToMenuCmd();
                }
            }
            else if (state == GameState.GameOver)
            {
                float pw = 360f, ph = 230f;
                var r = new Rect(sw * 0.5f - pw * 0.5f, sh * 0.5f - ph * 0.5f, pw, ph);
                GUI.Box(r, "");
                GUI.Label(new Rect(r.x, r.y + 16, pw, 42), "GAME OVER",
                    Style(32, new Color(1f, 0.32f, 0.32f), TextAnchor.MiddleCenter));
                GUI.Label(new Rect(r.x, r.y + 66, pw, 28), "SCORE: " + score,
                    Style(21, Color.white, TextAnchor.MiddleCenter));
                int best = PlayerPrefs.GetInt("HarbBest", 0);
                GUI.Label(new Rect(r.x, r.y + 96, pw, 24),
                    (score >= best && score > 0) ? "NEW RECORD!" : "BEST: " + best,
                    Style(16, gold, TextAnchor.MiddleCenter));
                if (GUI.Button(new Rect(r.x + pw * 0.5f - 110, r.y + 134, 220, 44), "PLAY AGAIN"))
                {
                    PlayClip(clipClick, 0.8f);
                    StartGameCmd();
                }
            }
        }
    }
}
