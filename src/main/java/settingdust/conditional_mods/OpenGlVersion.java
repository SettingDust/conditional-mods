package settingdust.conditional_mods;

import java.util.function.Supplier;

import static org.lwjgl.glfw.GLFW.*;

final class OpenGlVersion {
    private final Supplier<String> probe;
    private boolean checked;
    private String version;

    OpenGlVersion(Supplier<String> probe) {
        this.probe = probe;
    }

    boolean matches(VersionPredicate predicate) {
        if (!checked) {
            checked = true;
            try {
                var raw = probe.get();
                if (raw != null) {
                    var match = java.util.regex.Pattern.compile("^([1-9][0-9]*[.][0-9]+)\\b").matcher(raw.strip());
                    if (match.find()) version = match.group(1);
                }
            } catch (RuntimeException | LinkageError e) {
                System.getLogger("conditional_mods").log(System.Logger.Level.WARNING,
                        "Could not determine OpenGL version", e);
            }
        }
        return version != null && predicate.test(version);
    }

    static String detect() {
        if (!glfwInit()) throw new IllegalStateException("GLFW initialization failed");
        // GLFW may already belong to the loader. Never terminate it or change the current context.
        long window = 0;
        try {
            glfwWindowHint(GLFW_VISIBLE, GLFW_FALSE);
            if (Conditions.operatingSystem(System.getProperty("os.name", "")).equals("macos")) {
                // macOS defaults to legacy OpenGL 2.1 unless a core profile is requested.
                glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR, 3);
                glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR, 2);
                glfwWindowHint(GLFW_OPENGL_PROFILE, GLFW_OPENGL_CORE_PROFILE);
                glfwWindowHint(GLFW_OPENGL_FORWARD_COMPAT, GLFW_TRUE);
            }
            window = glfwCreateWindow(1, 1, "Conditional Mods", 0, 0);
            if (window == 0) throw new IllegalStateException("No OpenGL context available");
            return glfwGetWindowAttrib(window, GLFW_CONTEXT_VERSION_MAJOR) + "."
                    + glfwGetWindowAttrib(window, GLFW_CONTEXT_VERSION_MINOR);
        } finally {
            if (window != 0) glfwDestroyWindow(window);
            glfwDefaultWindowHints();
        }
    }
}
