package com.nametagicon.client.gui;

import com.mojang.blaze3d.Blaze3D;
import com.nametagicon.client.config.NametagIconConfig;
import com.nametagicon.client.config.NametagIconConfig.BadgeMode;
import com.nametagicon.client.config.NametagIconConfig.IconPosition;
import com.nametagicon.client.texture.IconTextureManager;
import com.nametagicon.client.texture.IconTextureManager.ImportResult;
import com.nametagicon.client.texture.IconTextureManager.LocalIconEntry;
import com.nametagicon.util.FormattedTextUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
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
    private static final String[] EMOJI_ROW_1 = { "\u2605", "\u2764", "\u2694", "\u26A1", "\u265B", "\u2666" };
    private static final String[] EMOJI_ROW_2 = { "\u2620", "\u2714", "\u273F", "\u2600", "\u2744", "\u266A" };
    private static final String[] FORMAT_CODES = { "&a", "&b", "&c", "&e", "&d", "&6", "&l", "&o", "&r" };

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
    private int textHelpY;
    private List<LocalIconEntry> visibleIcons = List.of();
    private EditBox customTextBox;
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
        this.previewHeight = 46;

        int modeY = this.previewTop + this.previewHeight + 5;
        int modeHalfW = (leftColWidth - 4) / 2;
        Button imageModeBtn = Button.builder(Component.translatable("button.nametagicon.mode_image"), btn -> {
            syncDraftTextFromBox();
            this.draft.badgeMode = BadgeMode.IMAGE;
            this.rebuildWidgets();
        }).bounds(this.panelLeft, modeY, modeHalfW, 20).build();
        imageModeBtn.active = this.draft.badgeMode != BadgeMode.IMAGE;
        this.addRenderableWidget(imageModeBtn);

        Button textModeBtn = Button.builder(Component.translatable("button.nametagicon.mode_text"), btn -> {
            this.draft.badgeMode = BadgeMode.TEXT;
            this.rebuildWidgets();
        }).bounds(this.panelLeft + modeHalfW + 4, modeY, leftColWidth - modeHalfW - 4, 20).build();
        textModeBtn.active = this.draft.badgeMode != BadgeMode.TEXT;
        this.addRenderableWidget(textModeBtn);

        if (this.draft.badgeMode == BadgeMode.IMAGE) {
            this.customTextBox = null;
            int actionY = modeY + 25;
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
            this.listTop = actionY + 25;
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
        } else {
            this.visibleIcons = List.of();
            this.totalPages = 1;
            int textY = modeY + 25;
            this.listLeft = this.panelLeft;
            this.listTop = textY - 3;
            this.listWidth = leftColWidth;

            this.customTextBox = new EditBox(
                this.font,
                this.panelLeft,
                textY,
                leftColWidth,
                20,
                Component.translatable("screen.nametagicon.text_input")
            );
            this.customTextBox.setMaxLength(FormattedTextUtil.MAX_TEXT_LENGTH);
            this.customTextBox.setValue(this.draft.customText);
            this.customTextBox.setHint(Component.translatable("screen.nametagicon.text_hint"));
            this.customTextBox.setResponder(val -> {
                this.draft.customText = FormattedTextUtil.sanitize(val);
                updateClearButtonState();
            });
            this.addRenderableWidget(this.customTextBox);

            int emojiY1 = textY + 24;
            addQuickInsertRow(EMOJI_ROW_1, emojiY1, 18, 2, false);
            int emojiY2 = emojiY1 + 20;
            addQuickInsertRow(EMOJI_ROW_2, emojiY2, 18, 2, false);
            int codeY = emojiY2 + 21;
            addQuickInsertRow(FORMAT_CODES, codeY, 18, 1, true);
            this.textHelpY = codeY + 22;
            this.listHeight = (this.textHelpY + 12) - this.listTop;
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

        boolean textMode = this.draft.badgeMode == BadgeMode.TEXT;
        this.clearButton = Button.builder(
            Component.translatable(textMode ? "button.nametagicon.clear_text" : "button.nametagicon.clear"),
            btn -> {
                if (this.draft.badgeMode == BadgeMode.TEXT) {
                    this.draft.customText = "";
                    if (this.customTextBox != null) {
                        this.customTextBox.setValue("");
                    }
                    setStatus(Component.translatable("status.nametagicon.cleared_text").getString(), 0xFFA0D8FF);
                } else {
                    this.draft.activeIconFile = "";
                    setStatus(Component.translatable("status.nametagicon.cleared").getString(), 0xFFA0D8FF);
                }
                this.rebuildWidgets();
            }
        ).bounds(footerStartX, footerY, footerBtnW, 20).build();
        updateClearButtonState();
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

        if (this.draft.badgeMode == BadgeMode.IMAGE) {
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
        } else if (this.textHelpY + 10 < this.height - 46) {
            context.centeredText(this.font, Component.translatable("screen.nametagicon.text_help"), this.panelLeft + this.previewWidth / 2, this.textHelpY, 0xFFAAAAAA);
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
        int baseTextY = this.previewTop + 24;
        int textX = centerX - textWidth / 2;

        if (this.draft.renderBackground) {
            context.fill(textX - 2, baseTextY - 1, textX + textWidth + 2, baseTextY + textHeight + 1, 0x66000000);
        }
        context.text(this.font, playerName, textX, baseTextY, 0xFFFFFFFF, false);

        if (!this.draft.enabled) {
            return;
        }

        int gap = this.draft.iconGap;
        if (this.draft.badgeMode == BadgeMode.TEXT) {
            Component badge = FormattedTextUtil.parse(this.draft.customText);
            if (badge.getString().isEmpty()) {
                return;
            }
            int badgeW = this.font.width(badge);
            int badgeX = (this.draft.position == IconPosition.LEFT)
                ? (textX - gap - badgeW)
                : (textX + textWidth + gap);
            int badgeY = baseTextY + this.draft.verticalOffset;
            if (this.draft.renderBackground) {
                context.fill(badgeX - 1, badgeY - 1, badgeX + badgeW + 1, badgeY + textHeight + 1, 0x66000000);
            }
            context.text(this.font, badge, badgeX, badgeY, 0xFFFFFFFF, false);
            return;
        }

        if (this.draft.activeIconFile.isEmpty()) {
            return;
        }
        LocalIconEntry entry = IconTextureManager.getInstance().getLocalIcon(this.draft.activeIconFile);
        if (entry == null || entry.textureId() == null) {
            return;
        }

        int size = this.draft.iconSize;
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
                this.draft.badgeMode = BadgeMode.IMAGE;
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
                        this.draft.badgeMode = BadgeMode.IMAGE;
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
        syncDraftTextFromBox();
        NametagIconConfig current = NametagIconConfig.get();
        current.copyFrom(this.draft);
        current.save();
        IconTextureManager.getInstance().syncOwnIconToServer();
        onClose();
    }

    private void addQuickInsertRow(String[] items, int y, int height, int gap, boolean isFormatCode) {
        int cols = items.length;
        int totalGap = gap * (cols - 1);
        int baseW = (this.previewWidth - totalGap) / cols;
        int extra = (this.previewWidth - totalGap) % cols;
        int curX = this.panelLeft;
        for (int i = 0; i < cols; i++) {
            String value = items[i];
            int btnW = baseW + (i < extra ? 1 : 0);
            Component label = isFormatCode ? formatButtonLabel(value) : Component.literal(value);
            this.addRenderableWidget(
                Button.builder(label, btn -> {
                    if (this.customTextBox != null) {
                        this.customTextBox.insertText(value);
                        this.setFocused(this.customTextBox);
                    }
                }).bounds(curX, y, btnW, height).build()
            );
            curX += btnW + gap;
        }
    }

    private static Component formatButtonLabel(String code) {
        if ("&r".equals(code)) {
            return Component.literal(code);
        }
        ChatFormatting fmt = ChatFormatting.getByCode(Character.toLowerCase(code.charAt(1)));
        return fmt != null ? Component.literal(code).setStyle(Style.EMPTY.applyFormat(fmt)) : Component.literal(code);
    }

    private void syncDraftTextFromBox() {
        if (this.customTextBox != null) {
            this.draft.customText = FormattedTextUtil.sanitize(this.customTextBox.getValue());
        }
    }

    private void updateClearButtonState() {
        if (this.clearButton != null) {
            this.clearButton.active = (this.draft.badgeMode == BadgeMode.TEXT)
                ? !this.draft.customText.isEmpty()
                : !this.draft.activeIconFile.isEmpty();
        }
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
