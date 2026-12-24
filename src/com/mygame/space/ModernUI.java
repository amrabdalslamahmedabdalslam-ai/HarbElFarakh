package com.mygame.space;
import android.graphics.*;

public class ModernUI {
    public static void drawPill(Canvas c, Paint p, float l, float t, float r, float b, int col1, int col2, int borderCol, String txt, float txtSize) {
        float rad = (b - t) / 2f;
        RectF rect = new RectF(l, t, r, b);
        p.setColor(Color.argb(110, 0, 0, 0));
        c.drawRoundRect(new RectF(l, t + 8, r, b + 8), rad, rad, p);
        p.setShader(new LinearGradient(l, t, l, b, col1, col2, Shader.TileMode.CLAMP));
        c.drawRoundRect(rect, rad, rad, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3.5f);
        p.setColor(borderCol);
        c.drawRoundRect(rect, rad, rad, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.WHITE);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(txtSize);
        c.drawText(txt, (l + r) / 2f, (t + b) / 2f + txtSize * 0.35f, p);
    }
}
EOF 
cat << 'EOF' > src/com/mygame/space/ModernUI.java
package com.mygame.space;
import android.graphics.*;

public class ModernUI {
    public static void drawPill(Canvas c, Paint p, float l, float t, float r, float b, int col1, int col2, int borderCol, String txt, float txtSize) {
        float rad = (b - t) / 2f;
        RectF rect = new RectF(l, t, r, b);
        p.setColor(Color.argb(110, 0, 0, 0));
        c.drawRoundRect(new RectF(l, t + 8, r, b + 8), rad, rad, p);
        p.setShader(new LinearGradient(l, t, l, b, col1, col2, Shader.TileMode.CLAMP));
        c.drawRoundRect(rect, rad, rad, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3.5f);
        p.setColor(borderCol);
        c.drawRoundRect(rect, rad, rad, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.WHITE);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(txtSize);
        c.drawText(txt, (l + r) / 2f, (t + b) / 2f + txtSize * 0.35f, p);
    }
}
