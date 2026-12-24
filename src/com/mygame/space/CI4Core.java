package com.mygame.space;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;

public class CI4Core {
    public static final String[] CHAPTERS = {
        "1. في مجرة بعيدة جداً", "2. شوكتان أفضل من واحدة", "3. لا أومليت بدون كسر البيض",
        "4. حقول الريش في يولكون-7", "5. انعطف عند سديم السلطعون", "6. مدينة البيض الكوكبية",
        "7. تائهون في الزمان والمكان", "8. انفجار المستعر الأعظم", "9. سباق مع الزمن",
        "10. مقر برجر الفضاء", "11. العودة لدرب التبانة", "12. الأومليت الأعظم"
    };

    public static final String[] BOSSES = {
        "الفرخة الخارقة", "السلطعون الآلي 1", "سفينة الدجاجة الأم",
        "الدجاجة اللانهائية", "السلطعون الآلي 2", "المدينة البيضية",
        "السفينة الأم الكلاسيكية", "قلب التفاحة", "السلطعون الآلي 3",
        "الطاهي الحديدي", "الدجاجة المتضاعفة", "مدفع البيض العملاق"
    };

    public static final String[] WEAPONS = {
        "مدفع الأيون", "مدفع النيوترون", "مدفع الليزر", "قلاية البرق", "مدفع البورون",
        "سرب الفوتونات", "تيار البوزيترون", "رشاش فولكان", "بندقية البلازما", "شوكة الأواني"
    };

    public static final int[] WEP_COLORS = {
        0xFFFF3333, 0xFF33FF55, 0xFFFF0044, 0xFF33CCFF, 0xFF00FF99,
        0xFFFF9900, 0xFF66FFFF, 0xFFFFDD00, 0xFFFF44FF, 0xFFCCCCCC
    };

    public static int goldenKeys = 0, foodMeter = 0, weaponLvl = 1, activeWep = 0;
    public static int keyChickenIdx = -1, keyTimer = 0;
    public static Bitmap[] galaxyBgs = new Bitmap[5];

    public static void init(Context c) {
        SharedPreferences sp = c.getSharedPreferences("ci4_data", 0);
        goldenKeys = sp.getInt("keys", 0);
        foodMeter = sp.getInt("food", 0);
        for (int i = 0; i < 5; i++) {
            int id = c.getResources().getIdentifier("galaxy_bg_" + (i + 1), "drawable", c.getPackageName());
            if (id != 0) galaxyBgs[i] = BitmapFactory.decodeResource(c.getResources(), id);
        }
    }

    public static void save(Context c) {
        c.getSharedPreferences("ci4_data", 0).edit()
            .putInt("keys", goldenKeys).putInt("food", foodMeter).apply();
    }

    public static void drawHud(Canvas c, Paint p, float w, float h, int level) {
        int ch = Math.min(11, (level - 1) / 10);
        p.setTextAlign(Paint.Align.LEFT);
        p.setTextSize(28);
        p.setColor(0xFFFFD700);
        c.drawText("🔑 " + goldenKeys + " | 🍗 " + foodMeter + "/50", 25, 115, p);
        p.setColor(0xFF66FFFF);
        c.drawText("🔫 " + WEAPONS[activeWep] + " [Lv." + weaponLvl + "]", 25, 150, p);
        if ((level % 10) == 0) {
            p.setColor(0xFFFF5555);
            c.drawText("⚠️ الزعيم: " + BOSSES[ch], 25, 185, p);
        }
    }
}
