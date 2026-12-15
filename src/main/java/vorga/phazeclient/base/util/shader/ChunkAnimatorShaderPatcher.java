package vorga.phazeclient.base.util.shader;

import java.util.regex.Pattern;

public final class ChunkAnimatorShaderPatcher {

    private ChunkAnimatorShaderPatcher() {
    }

    private static final String PATCH_MARKER = "PhazeChunkAnimBlock";

    public static final int CHUNK_ANIM_UBO_BINDING = 0;

    private static final String FRAGMENT_PATCH_MARKER = "phaze_dither_threshold";

    private static final Pattern MESH_ID_ASSIGN =
            Pattern.compile("((?:_draw_id|_vert_mesh_id)\\s*=\\s*[^;]+;)");

    private static final String OFFSET_PATCH_TEMPLATE =
            "$1\n    vec4 phazeAnimData = phazeChunkData[int({mesh_id}) & 0xFF];\n"
          + "    if (u_PhazeChunkAnimMode == 1) { _vert_position += phazeAnimData.xyz; }\n"
          + "    v_PhazeChunkAnimFade = ((u_PhazeChunkAnimMode == 2 || u_PhazeChunkAnimMode == 3) ? phazeAnimData.w : 1.0);\n"
          + "    if (u_PhazeChunkAnimMode == 3 && phazeAnimData.w < 1.0) {"
          + " _vert_position = mix(vec3(8.0), _vert_position, phazeAnimData.w); }";

    private static final String FRAGMENT_DECL =
              "\nin float v_PhazeChunkAnimFade;"
            + "\nuniform int u_PhazeFadeStyle;"
            + "\nuniform vec3 u_PhazeFogMixColor;"
            + "\nconst float phaze_kBayer4x4[16] = float[16]("
            + "\n     0.0/16.0,  8.0/16.0,  2.0/16.0, 10.0/16.0,"
            + "\n    12.0/16.0,  4.0/16.0, 14.0/16.0,  6.0/16.0,"
            + "\n     3.0/16.0, 11.0/16.0,  1.0/16.0,  9.0/16.0,"
            + "\n    15.0/16.0,  7.0/16.0, 13.0/16.0,  5.0/16.0"
            + "\n);"
            + "\nfloat phaze_dither_threshold(vec2 fragCoord) {"
            + "\n    int x = int(mod(fragCoord.x, 4.0));"
            + "\n    int y = int(mod(fragCoord.y, 4.0));"
            + "\n    return phaze_kBayer4x4[y * 4 + x];"
            + "\n}\n";

    private static final Pattern FRAG_MAIN_OPEN =
            Pattern.compile("(void\\s+main\\s*\\(\\s*\\)\\s*\\{)");
    private static final String FRAG_DISCARD_PATCH =
              "$1\n    if (u_PhazeFadeStyle == 0"
            + " && v_PhazeChunkAnimFade < 1.0"
            + " && v_PhazeChunkAnimFade <= phaze_dither_threshold(gl_FragCoord.xy)) {"
            + "\n        discard;"
            + "\n    }";

    private static final Pattern FRAG_COLOR_ASSIGN =
            Pattern.compile("((?:fragColor|out_FragColor)\\s*=\\s*[^;]+;)");
    private static final String FRAG_FOGMIX_PATCH_TEMPLATE =
              "$1\n    if (u_PhazeFadeStyle == 1 && v_PhazeChunkAnimFade < 1.0) {"
            + "\n        {frag_color} = mix({frag_color}, vec4(u_PhazeFogMixColor, {frag_color}.a),"
            + " 1.0 - v_PhazeChunkAnimFade);"
            + "\n    }";

    public static String patch(String original) {
        if (original == null) {
            return null;
        }
        String meshIdToken = detectMeshIdToken(original);
        boolean isVertex = original.contains("_vert_position")
                && meshIdToken != null;
        if (isVertex) {
            if (original.contains(PATCH_MARKER)) {
                return original;
            }
            return patchVertex(original, meshIdToken);
        }
        boolean isChunkFragment = original.contains("u_BlockTex")
                && (original.contains("out vec4 fragColor")
                    || original.contains("out vec4 out_FragColor"));
        if (isChunkFragment) {
            if (original.contains(FRAGMENT_PATCH_MARKER)) {
                return original;
            }
            return patchFragment(original);
        }
        return original;
    }

    private static String detectMeshIdToken(String original) {
        if (original.contains("_draw_id")) {
            return "_draw_id";
        }
        if (original.contains("_vert_mesh_id")) {
            return "_vert_mesh_id";
        }
        return null;
    }

    private static String detectFragColorToken(String original) {
        if (original.contains("out vec4 fragColor")) {
            return "fragColor";
        }
        if (original.contains("out vec4 out_FragColor")) {
            return "out_FragColor";
        }
        return null;
    }


    private static String patchVertex(String original, String meshIdToken) {
        int insertAt = findUniformInsertionPoint(original);
        if (insertAt < 0) {
            return original;
        }
        String withUniforms = original.substring(0, insertAt)
                + "\nlayout(std140) uniform PhazeChunkAnimBlock {"
                + "\n    vec4 phazeChunkData[256];"
                + "\n};"
                + "\nuniform int u_PhazeChunkAnimMode;"
                + "\nout float v_PhazeChunkAnimFade;\n"
                + original.substring(insertAt);

        String offsetPatch = OFFSET_PATCH_TEMPLATE
                .replace("{mesh_id}", meshIdToken);
        String result = MESH_ID_ASSIGN.matcher(withUniforms)
                .replaceFirst(offsetPatch);
        if (result.equals(withUniforms)) {
            return original;
        }
        return result;
    }

    private static String patchFragment(String original) {
        String fragColorToken = detectFragColorToken(original);
        if (fragColorToken == null) {
            return original;
        }
        int insertAt = findUniformInsertionPoint(original);
        if (insertAt < 0) {
            return original;
        }
        String withDecl = original.substring(0, insertAt)
                + FRAGMENT_DECL
                + original.substring(insertAt);

        String afterDiscard = FRAG_MAIN_OPEN.matcher(withDecl)
                .replaceFirst(FRAG_DISCARD_PATCH);
        if (afterDiscard.equals(withDecl)) {
            return original;
        }

        String fogMixPatch = FRAG_FOGMIX_PATCH_TEMPLATE
                .replace("{frag_color}", fragColorToken);
        String result = FRAG_COLOR_ASSIGN.matcher(afterDiscard)
                .replaceFirst(fogMixPatch);
        if (result.equals(afterDiscard)) {
            return afterDiscard;
        }
        return result;
    }

    private static int findUniformInsertionPoint(String source) {
        if (source.isEmpty()) {
            return -1;
        }
        int charPos = 0;
        int lastDirectiveEnd = -1;
        while (charPos < source.length()) {
            int lineEnd = source.indexOf('\n', charPos);
            if (lineEnd < 0) lineEnd = source.length();
            String line = source.substring(charPos, lineEnd).trim();
            if (line.isEmpty() || line.startsWith("//")) {
                charPos = lineEnd + 1;
                continue;
            }
            if (line.startsWith("#")) {
                lastDirectiveEnd = lineEnd;
                charPos = lineEnd + 1;
                continue;
            }
            return lastDirectiveEnd >= 0 ? lastDirectiveEnd : charPos;
        }
        return lastDirectiveEnd;
    }
}
