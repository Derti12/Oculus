import java.io.IOException;

/**
 * Two shaders of the game that also know the age of the world. Below zero, which no world has, the client does not darken
 * the world behind a window; still further below, it does not draw the chest around the slots either. See Lens.java,
 * which tells one player such an age while a scene goes on.
 * <p>
 * They are copies for one version of the game and lie in a folder that other versions do not read: there windows are as
 * usual.
 */
final class Glass {

    /** For resource pack format 97, which is 26.3. */
    static final String FOLDER = "oculus_26_3";

    private static final String BLOCKS = """
            #version 330
            #extension GL_ARB_separate_shader_objects : require

            layout(std140) uniform DynamicTransforms {
                mat4 ModelViewMat;
                mat4 TextureMat;
                vec4 ColorModulator;
                vec3 ModelOffset;
            };

            layout(std140) uniform Globals {
                ivec3 CameraBlockPos;
                float GlintAlpha;
                vec3 CameraOffset;
                float GameTime;
                vec2 ScreenSize;
                int MenuBlurRadius;
                int UseRgss;
            };

            """;

    private Glass() {
    }

    static void write() throws IOException {
        // The darkness is a gradient of exactly these two colors: 0xC0101010 to 0xD0101010.
        shader("gui", """
                layout(location = 0) in vec4 vertexColor;

                layout(location = 0) out vec4 fragColor;

                void main() {
                    vec4 color = vertexColor;
                    if (color.a == 0.0) {
                        discard;
                    }
                    if (GameTime < 0.0 && color.a > 0.74 && color.a < 0.83 && abs(color.r - 0.0627) < 0.003
                            && abs(color.g - 0.0627) < 0.003 && abs(color.b - 0.0627) < 0.003) {
                        discard;
                    }
                    fragColor = color * ColorModulator;
                }
                """);
        // Pictures of containers are 256x256; everything else that is drawn meanwhile comes from bigger atlases.
        shader("position_tex_color", """
                uniform sampler2D Sampler0;

                layout(location = 0) in vec2 texCoord0;
                layout(location = 1) in vec4 vertexColor;

                layout(location = 0) out vec4 fragColor;

                void main() {
                    vec4 color = texture(Sampler0, texCoord0) * vertexColor;
                    if (color.a == 0.0) {
                        discard;
                    }
                    if (GameTime < -0.5 && textureSize(Sampler0, 0) == ivec2(256, 256)) {
                        discard;
                    }
                    fragColor = color * ColorModulator;
                }
                """);
    }

    private static void shader(String name, String body) throws IOException {
        PackGenerator.write(FOLDER + "/assets/minecraft/shaders/core/" + name + ".fsh", BLOCKS + body);
    }
}
