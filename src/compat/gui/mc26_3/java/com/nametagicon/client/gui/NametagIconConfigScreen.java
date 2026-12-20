package com.nametagicon.client.gui;

import com.mojang.blaze3d.Blaze3D;
import com.nametagicon.client.config.NametagIconConfig;
import com.nametagicon.client.config.NametagIconConfig.IconPosition;
import com.nametagicon.client.texture.IconTextureManager;
import com.nametagicon.client.texture.IconTextureManager.ImportResult;
import com.nametagicon.client.texture.IconTextureManager.LocalIconEntry;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.sdl.SDLDialog;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.sdl.SDL_DialogFileFilter;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Function;
import java.util.function.IntConsumer;

public class NametagIconConfigScreen extends Screen {
    private static final int ROW_HEIGHT = 24;

    private final Screen parent;
    private final NametagIconConfig draft;

    private int listPage = 0;
    private int pageSize = 4;
    private int totalPages = 1;
    private String statusMessage = "";
    private int statusColor = 0xFFA0FFA0;
    private volatile boolean pickingFile = false;

    private int panelLeft;
    private int panelWidth;
    private int previewLeft;
    private int previewTop;
    private int previewWidth;
    private int previewHeight;
    private int listLeft;
    private int listTop;
    private int listWidth;
    private int listHeight;
    private List<LocalIconEntry> visibleIcons = List.of();
    private Button clearButton;

    public NametagIconConfigScreen(Screen parent) {
        super(Component.translatable("screen.nametagicon.title"));
        this.parent = parent;
        this.draft = NametagIconConfig.get().copy();
    }

    @Override
    protected void init() {
        super.init();

        int margin = 16;
        this.panelWidth = Math.min(540, Math.max(360, this.width - margin * 2));
        this.panelLeft = (this.width - this.panelWidth) / 2;

        int topY = 44;
        int footerY = this.height - 28;
        int leftColWidth = (this.panelWidth - 12) / 2;
        int rightColLeft = this.panelLeft + leftColWidth + 12;
        int rightColWidth = this.panelWidth - leftColWidth - 12;

        this.previewLeft = this.panelLeft;
        this.previewTop = topY;
        this.previewWidth = leftColWidth;
        this.previewHeight = 50;

        int actionY = this.previewTop + this.previewHeight + 6;
        int halfBtnWidth = (leftColWidth - 4) / 2;
        this.addRenderableWidget(
            Button.builder(Component.translatable("button.nametagicon.upload"), btn -> openFilePicker())
                .bounds(this.panelLeft, actionY, halfBtnWidth, 20)
                .build()
        );
        this.addRenderableWidget(
            Button.builder(Component.translatable("button.nametagicon.open_folder"), btn -> openIconsFolder())
                .bounds(this.panelLeft + halfBtnWidth + 4, actionY, leftColWidth - halfBtnWidth - 4, 20)
                .build()
        );

        this.listLeft = this.panelLeft;
        this.listTop = actionY + 26;
        int availListHeight = Math.max(ROW_HEIGHT, (footerY - 24) - this.listTop);
        this.pageSize = Math.max(1, Math.min(6, availListHeight / ROW_HEIGHT));
        this.listWidth = leftColWidth;
        this.listHeight = this.pageSize * ROW_HEIGHT + 4;

        List<LocalIconEntry> allIcons = IconTextureManager.getInstance().getLocalIcons();
        this.totalPages = Math.max(1, (int) Math.ceil(allIcons.size() / (double) this.pageSize));
        this.listPage = Math.max(0, Math.min(this.listPage, this.totalPages - 1));

        int startIdx = this.listPage * this.pageSize;
        int endIdx = Math.min(allIcons.size(), startIdx + this.pageSize);
        this.visibleIcons = allIcons.subList(startIdx, endIdx);

        for (int i = 0; i < this.visibleIcons.size(); i++) {
            LocalIconEntry entry = this.visibleIcons.get(i);
            int rowY = this.listTop + 2 + i * ROW_HEIGHT;
            boolean active = entry.fileName().equals(this.draft.activeIconFile);
            String shortName = trimName(entry.fileName(), Math.max(10, (this.listWidth - 62) / 6));
            String label = (active ? "> " : "") + shortName + " (" + entry.resolutionLabel() + ")";

            this.addRenderableWidget(
                Button.builder(Component.literal(label), btn -> {
                    this.draft.activeIconFile = entry.fileName();
                    setStatus(Component.translatable("status.nametagicon.equipped", entry.fileName(), entry.resolutionLabel()).getString(), 0xFFA0FFA0);
                    this.rebuildWidgets();
                }).bounds(this.listLeft + 24, rowY + 2, this.listWidth - 48, 20).build()
            );

            this.addRenderableWidget(
                Button.builder(Component.literal("X"), btn -> {
                    String deletedName = entry.fileName();
                    if (IconTextureManager.getInstance().deleteLocalIcon(deletedName)) {
                        if (deletedName.equals(this.draft.activeIconFile)) {
                            this.draft.activeIconFile = "";
                        }
                        setStatus(Component.translatable("status.nametagicon.deleted", deletedName).getString(), 0xFFFFD080);
                        this.rebuildWidgets();
                    }
                }).bounds(this.listLeft + this.listWidth - 22, rowY + 2, 20, 20).build()
            );
        }

        if (this.totalPages > 1) {
            int pagerY = this.listTop + this.listHeight + 2;
            Button prevBtn = Button.builder(Component.literal("<"), btn -> {
                if (this.listPage > 0) {
                    this.listPage--;
                    this.rebuildWidgets();
                }
            }).bounds(this.listLeft, pagerY, 24, 16).build();
            prevBtn.active = this.listPage > 0;
            this.addRenderableWidget(prevBtn);

            Button nextBtn = Button.builder(Component.literal(">"), btn -> {
                if (this.listPage + 1 < this.totalPages) {
                    this.listPage++;
                    this.rebuildWidgets();
                }
            }).bounds(this.listLeft + this.listWidth - 24, pagerY, 24, 16).build();
            nextBtn.active = this.listPage + 1 < this.totalPages;
            this.addRenderableWidget(nextBtn);
        }

        int step = 24;
        this.addRenderableWidget(
            Button.builder(enabledLabel(), btn -> {
                this.draft.enabled = !this.draft.enabled;
                btn.setMessage(enabledLabel());
            }).bounds(rightColLeft, topY, rightColWidth, 20).build()
        );

        this.addRenderableWidget(
            Button.builder(positionLabel(), btn -> {
                this.draft.position = (this.draft.position == IconPosition.LEFT) ? IconPosition.RIGHT : IconPosition.LEFT;
                btn.setMessage(positionLabel());
            }).bounds(rightColLeft, topY + step, rightColWidth, 20).build()
        );

        this.addRenderableWidget(new IntSlider(
            rightColLeft, topY + step * 2, rightColWidth, 20,
            8, 18, this.draft.iconSize,
            v -> Component.translatable("option.nametagicon.size", v),
            v -> this.draft.iconSize = v
        ));

        this.addRenderableWidget(new IntSlider(
            rightColLeft, topY + step * 3, rightColWidth, 20,
            1, 8, this.draft.iconGap,
            v -> Component.translatable("option.nametagicon.gap", v),
            v -> this.draft.iconGap = v
        ));

        this.addRenderableWidget(new IntSlider(
            rightColLeft, topY + step * 4, rightColWidth, 20,
            -4, 4, this.draft.verticalOffset,
            v -> Component.translatable("option.nametagicon.vertical_offset", v),
            v -> this.draft.verticalOffset = v
        ));

        this.addRenderableWidget(
            Button.builder(backgroundLabel(), btn -> {
                this.draft.renderBackground = !this.draft.renderBackground;
                btn.setMessage(backgroundLabel());
            }).bounds(rightColLeft, topY + step * 5, rightColWidth, 20).build()
        );

        this.addRenderableWidget(
            Button.builder(showOwnLabel(), btn -> {
                this.draft.showOwnNametag = !this.draft.showOwnNametag;
                btn.setMessage(showOwnLabel());
            }).bounds(rightColLeft, topY + step * 6, rightColWidth, 20).build()
        );

        this.addRenderableWidget(
            Button.builder(syncLabel(), btn -> {
                this.draft.multiplayerSync = !this.draft.multiplayerSync;
                btn.setMessage(syncLabel());
            }).bounds(rightColLeft, topY + step * 7, rightColWidth, 20).build()
        );

        int footerBtnW = Math.min(130, (this.panelWidth - 12) / 3);
        int footerStartX = this.panelLeft + (this.panelWidth - (footerBtnW * 3 + 12)) / 2;

        this.clearButton = Button.builder(Component.translatable("button.nametagicon.clear"), btn -> {
            this.draft.activeIconFile = "";
            setStatus(Component.translatable("status.nametagicon.cleared").getString(), 0xFFA0D8FF);
            this.rebuildWidgets();
        }).bounds(footerStartX, footerY, footerBtnW, 20).build();
        this.clearButton.active = !this.draft.activeIconFile.isEmpty();
        this.addRenderableWidget(this.clearButton);

        this.addRenderableWidget(
            Button.builder(Component.translatable("button.nametagicon.cancel"), btn -> onClose())
                .bounds(footerStartX + footerBtnW + 6, footerY, footerBtnW, 20)
                .build()
        );

        this.addRenderableWidget(
            Button.builder(Component.translatable("button.nametagicon.save"), btn -> saveAndClose())
                .bounds(footerStartX + (footerBtnW + 6) * 2, footerY, footerBtnW, 20)
                .build()
        );
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        super.extractBackground(context, mouseX, mouseY, delta);
        context.fill(this.previewLeft, this.previewTop, this.previewLeft + this.previewWidth, this.previewTop + this.previewHeight, 0x9912141A);
        context.fill(this.listLeft, this.listTop, this.listLeft + this.listWidth, this.listTop + this.listHeight, 0x8012141A);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        super.extractRenderState(context, mouseX, mouseY, delta);

        context.centeredText(this.font, this.title, this.width / 2, 10, 0xFFFFFFFF);
        context.centeredText(this.font, Component.translatable("screen.nametagicon.subtitle"), this.width / 2, 24, 0xFFBBBBBB);

        context.text(this.font, Component.translatable("screen.nametagicon.preview"), this.previewLeft + 6, this.previewTop + 4, 0xFF99CCFF);
        renderPreviewNametag(context);

        if (this.visibleIcons.isEmpty()) {
            context.centeredText(this.font, Component.translatable("screen.nametagicon.empty_line1"), this.listLeft + this.listWidth / 2, this.listTop + 12, 0xFFAAAAAA);
            context.centeredText(this.font, Component.translatable("screen.nametagicon.empty_line2"), this.listLeft + this.listWidth / 2, this.listTop + 24, 0xFF888888);
        } else {
            for (int i = 0; i < this.visibleIcons.size(); i++) {
                LocalIconEntry entry = this.visibleIcons.get(i);
                int rowY = this.listTop + 2 + i * ROW_HEIGHT;
                int boxX = this.listLeft + 2;
                int boxY = rowY + 2;
                boolean active = entry.fileName().equals(this.draft.activeIconFile);
                context.fill(boxX, boxY, boxX + 20, boxY + 20, active ? 0xAA3A8C4A : 0xAA252932);
                Identifier texId = entry.textureId();
                if (texId != null) {
                    context.blit(RenderPipelines.GUI_TEXTURED, texId, boxX + 2, boxY + 2, 0.0f, 0.0f, 16, 16, 16, 16);
                }
            }
        }

        if (this.totalPages > 1) {
            int pagerY = this.listTop + this.listHeight + 6;
            context.centeredText(this.font, (this.listPage + 1) + " / " + this.totalPages, this.listLeft + this.listWidth / 2, pagerY, 0xFFCCCCCC);
        }

        if (!this.statusMessage.isEmpty()) {
            context.centeredText(this.font, this.statusMessage, this.width / 2, this.height - 42, this.statusColor);
        }
    }

    private void renderPreviewNametag(GuiGraphicsExtractor context) {
        String playerName = (this.minecraft != null && this.minecraft.player != null)
            ? this.minecraft.player.getName().getString()
            : "Player";
        int textWidth = this.font.width(playerName);
        int textHeight = 8;

        int centerX = this.previewLeft + this.previewWidth / 2;
        int baseTextY = this.previewTop + 26;
        int textX = centerX - textWidth / 2;

        if (this.draft.renderBackground) {
            context.fill(textX - 2, baseTextY - 1, textX + textWidth + 2, baseTextY + textHeight + 1, 0x66000000);
        }
        context.text(this.font, playerName, textX, baseTextY, 0xFFFFFFFF, false);

        if (!this.draft.enabled || this.draft.activeIconFile.isEmpty()) {
            return;
        }
        LocalIconEntry entry = IconTextureManager.getInstance().getLocalIcon(this.draft.activeIconFile);
        if (entry == null || entry.textureId() == null) {
            return;
        }

        int size = this.draft.iconSize;
        int gap = this.draft.iconGap;
        int iconX = (this.draft.position == IconPosition.LEFT)
            ? (textX - gap - size)
            : (textX + textWidth + gap);
        int iconY = baseTextY + (textHeight - size) / 2 + this.draft.verticalOffset;

        if (this.draft.renderBackground) {
            context.fill(iconX - 1, iconY - 1, iconX + size + 1, iconY + size + 1, 0x66000000);
        }
        context.blit(RenderPipelines.GUI_TEXTURED, entry.textureId(), iconX, iconY, 0.0f, 0.0f, size, size, size, size);
    }

    @Override
    public void onFilesDrop(List<Path> paths) {
        if (paths == null || paths.isEmpty()) {
            return;
        }
        ImportResult lastResult = null;
        for (Path path : paths) {
            ImportResult res = IconTextureManager.getInstance().importIconFile(path);
            if (res.success() && res.entry() != null) {
                this.draft.activeIconFile = res.entry().fileName();
            }
            lastResult = res;
        }
        if (lastResult != null) {
            setStatus(lastResult.message(), lastResult.success() ? 0xFFA0FFA0 : 0xFFFF8080);
        }
        this.rebuildWidgets();
    }

    private void openFilePicker() {
        if (this.pickingFile || this.minecraft == null) {
            return;
        }
        this.pickingFile = true;
        NametagIconConfig.ensureDirectories();
        String defaultPath = NametagIconConfig.getIconsDir().toAbsolutePath().toString() + "/";
        Minecraft mc = this.minecraft;
        long windowHandle = mc.getWindow() != null ? mc.getWindow().handle() : 0L;

        ByteBuffer nameBuf = MemoryUtil.memUTF8("PNG Images");
        ByteBuffer patBuf = MemoryUtil.memUTF8("png");
        SDL_DialogFileFilter.Buffer filters = SDL_DialogFileFilter.calloc(1);
        filters.get(0).name(nameBuf).pattern(patBuf);

        SDL_DialogFileCallback[] callbackRef = new SDL_DialogFileCallback[1];
        SDL_DialogFileCallback callback = SDL_DialogFileCallback.create((userdata, filelist, filter) -> {
            String selected = null;
            if (filelist != 0L) {
                long firstFilePtr = MemoryUtil.memGetAddress(filelist);
                if (firstFilePtr != 0L) {
                    selected = MemoryUtil.memUTF8Safe(firstFilePtr);
                }
            }
            String chosen = selected;
            mc.execute(() -> {
                try {
                    if (callbackRef[0] != null) {
                        callbackRef[0].free();
                    }
                    filters.free();
                    MemoryUtil.memFree(nameBuf);
                    MemoryUtil.memFree(patBuf);
                } finally {
                    this.pickingFile = false;
                }
                if (chosen != null && !chosen.isBlank()) {
                    Path chosenPath = Path.of(chosen);
                    ImportResult res = IconTextureManager.getInstance().importIconFile(chosenPath);
                    if (res.success() && res.entry() != null) {
                        this.draft.activeIconFile = res.entry().fileName();
                    }
                    setStatus(res.message(), res.success() ? 0xFFA0FFA0 : 0xFFFF8080);
                    this.rebuildWidgets();
                }
            });
        });
        callbackRef[0] = callback;

        try {
            SDLDialog.SDL_ShowOpenFileDialog(callback, 0L, windowHandle, filters, defaultPath, false);
        } catch (Throwable t) {
            callback.free();
            filters.free();
            MemoryUtil.memFree(nameBuf);
            MemoryUtil.memFree(patBuf);
            this.pickingFile = false;
        }
    }

    private void openIconsFolder() {
        NametagIconConfig.ensureDirectories();
        Blaze3D.openPath(NametagIconConfig.getIconsDir());
    }

    private void saveAndClose() {
        NametagIconConfig current = NametagIconConfig.get();
        current.copyFrom(this.draft);
        current.save();
        IconTextureManager.getInstance().syncOwnIconToServer();
        onClose();
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.parent);
        }
    }

    private void setStatus(String message, int color) {
        this.statusMessage = message != null ? message : "";
        this.statusColor = color;
    }

    private Component enabledLabel() {
        return Component.translatable(this.draft.enabled ? "option.nametagicon.enabled.on" : "option.nametagicon.enabled.off");
    }

    private Component positionLabel() {
        return Component.translatable(
            this.draft.position == IconPosition.LEFT ? "option.nametagicon.position.left" : "option.nametagicon.position.right"
        );
    }

    private Component backgroundLabel() {
        return Component.translatable(
            this.draft.renderBackground ? "option.nametagicon.background.on" : "option.nametagicon.background.off"
        );
    }

    private Component showOwnLabel() {
        return Component.translatable(
            this.draft.showOwnNametag ? "option.nametagicon.show_own.on" : "option.nametagicon.show_own.off"
        );
    }

    private Component syncLabel() {
        return Component.translatable(
            this.draft.multiplayerSync ? "option.nametagicon.sync.on" : "option.nametagicon.sync.off"
        );
    }

    private static String trimName(String name, int maxLen) {
        if (name.length() <= maxLen) {
            return name;
        }
        return name.substring(0, Math.max(4, maxLen - 3)) + "...";
    }

    private static final class IntSlider extends AbstractSliderButton {
        private final int min;
        private final int max;
        private final Function<Integer, Component> labelFactory;
        private final IntConsumer onChange;

        IntSlider(
            int x,
            int y,
            int width,
            int height,
            int min,
            int max,
            int initial,
            Function<Integer, Component> labelFactory,
            IntConsumer onChange
        ) {
            super(x, y, width, height, labelFactory.apply(initial), toNormalized(initial, min, max));
            this.min = min;
            this.max = max;
            this.labelFactory = labelFactory;
            this.onChange = onChange;
        }

        private static double toNormalized(int val, int min, int max) {
            if (max <= min) {
                return 0.0;
            }
            return Math.max(0.0, Math.min(1.0, (double) (val - min) / (double) (max - min)));
        }

        private int currentInt() {
            return (int) Math.round(this.min + this.value * (this.max - this.min));
        }

        @Override
        protected void updateMessage() {
            this.setMessage(this.labelFactory.apply(currentInt()));
        }

        @Override
        protected void applyValue() {
            this.onChange.accept(currentInt());
        }
    }
}
