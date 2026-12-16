package settingdust.conditional_mods.client;

import me.fzzyhmstrs.fzzy_config.api.ConfigApiJava;
import me.fzzyhmstrs.fzzy_config.api.FileType;
import me.fzzyhmstrs.fzzy_config.api.RegisterType;
import me.fzzyhmstrs.fzzy_config.config.Config;
import me.fzzyhmstrs.fzzy_config.config.ConfigAction;
import me.fzzyhmstrs.fzzy_config.entry.EntryCreator;
import me.fzzyhmstrs.fzzy_config.entry.EntryTransient;
import me.fzzyhmstrs.fzzy_config.util.AllowableStrings;
import me.fzzyhmstrs.fzzy_config.util.FcText;
import me.fzzyhmstrs.fzzy_config.validation.minecraft.ValidatedIdentifier;
import me.fzzyhmstrs.fzzy_config.validation.misc.ValidatedBoolean;
import me.fzzyhmstrs.fzzy_config.validation.misc.ValidatedString;
import settingdust.conditional_mods.export.ProfileNames;
import settingdust.conditional_mods.export.SideRuleExporter;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.Map;
import java.util.function.Supplier;

public final class ClientConfig extends Config {
    public ValidatedString profile;
    public ValidatedBoolean developmentMode = new ValidatedBoolean(true);
    public ExportButton export;

    public static void register(Path gameDir, String loader, Supplier<Map<String, SideRuleExporter.Side>> metadata) {
        ConfigApiJava.registerAndLoadConfig(() -> new ClientConfig(gameDir, loader, metadata), RegisterType.CLIENT);
    }

    private ClientConfig(Path gameDir, String loader, Supplier<Map<String, SideRuleExporter.Side>> metadata) {
        super(new ValidatedIdentifier("conditional_mods", "config").get());
        profile = new ValidatedString("default", new AllowableStrings(
                value -> !value.isBlank(), () -> ProfileNames.read(gameDir.resolve("config/conditional_mods/rules"))));
        export = new ExportButton(gameDir, loader, metadata);
    }

    @Override public FileType fileType() { return FileType.JSON; }

    public final class ExportButton implements EntryCreator, EntryTransient {
        private final Path gameDir;
        private final String loader;
        private final Supplier<Map<String, SideRuleExporter.Side>> metadata;
        private volatile String result;
        private volatile boolean busy;

        private ExportButton(Path gameDir, String loader, Supplier<Map<String, SideRuleExporter.Side>> metadata) {
            this.gameDir = gameDir;
            this.loader = loader;
            this.metadata = metadata;
        }

        @Override public List<Creator> createEntry(CreatorContext context) {
            if (!developmentMode.get()) return List.of();
            return new ConfigAction.Builder()
                    .title(() -> result == null ? FcText.INSTANCE.translatable("conditional_mods.export.button")
                            : FcText.INSTANCE.literal(result))
                    .active(() -> developmentMode.get() && !busy)
                    .build(this::start).createEntry(context);
        }

        private void start() {
            if (busy || !developmentMode.get()) return;
            busy = true;
            result = "…";
            try {
                var mods = metadata.get();
                CompletableFuture.runAsync(() -> {
                    try {
                        result = SideRuleExporter.export(gameDir, loader, mods);
                    } catch (IOException | RuntimeException e) {
                        failed(e);
                    } finally {
                        busy = false;
                    }
                });
            } catch (RuntimeException | LinkageError e) {
                failed(e);
                busy = false;
            }
        }

        private void failed(Throwable e) {
            System.getLogger("conditional_mods").log(System.Logger.Level.ERROR, "Cannot export side rules", e);
            result = "Export failed — see log";
        }
    }
}
