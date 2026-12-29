// ============================================================
//  HarbPlayerSettingsSetup.cs — يضبط إعدادات اللاعب برمجياً
//  عند فتح المشروع في المحرر (بما فيه محرر البناء السحابي)،
//  حتى تكون إعدادات Android موحّدة ولا تعتمد على ضبط يدوي.
// ============================================================
#if UNITY_EDITOR
using UnityEditor;
using UnityEngine;

[InitializeOnLoad]
public static class HarbPlayerSettingsSetup
{
    static HarbPlayerSettingsSetup()
    {
        try
        {
            PlayerSettings.companyName = "HarbElFarakh";
            PlayerSettings.productName = "HarbElFarakh";
            PlayerSettings.bundleVersion = "1.0.0";

            PlayerSettings.SetApplicationIdentifier(
                NamedBuildTarget.Android, "com.harbelfarakh.game");

            PlayerSettings.defaultOrientation = UIOrientation.Landscape;
            PlayerSettings.allowedAutorotateToPortrait = false;
            PlayerSettings.allowedAutorotateToPortraitUpsideDown = false;
            PlayerSettings.allowedAutorotateToLandscapeLeft = true;
            PlayerSettings.allowedAutorotateToLandscapeRight = true;

            PlayerSettings.SetScriptingBackend(
                NamedBuildTarget.Android, ScriptingImplementation.IL2CPP);
            PlayerSettings.Android.targetArchitectures = AndroidArchitecture.Arm64;

            // ضمان وجود مشهد اللعبة في قائمة البناء
            const string scenePath = "Assets/Scenes/Main.unity";
            var scenes = EditorBuildSettings.scenes;
            bool found = false;
            foreach (var s in scenes)
            {
                if (s.path == scenePath) { found = true; break; }
            }
            if (!found)
            {
                var list = new System.Collections.Generic.List<EditorBuildSettingsScene>(scenes);
                list.Add(new EditorBuildSettingsScene(scenePath, true));
                EditorBuildSettings.scenes = list.ToArray();
            }

            Debug.Log("[HarbElFarakh] PlayerSettings applied (Android, IL2CPP, ARM64, Landscape).");
        }
        catch (System.Exception ex)
        {
            Debug.LogWarning("[HarbElFarakh] PlayerSettings setup skipped: " + ex.Message);
        }
    }
}
#endif
