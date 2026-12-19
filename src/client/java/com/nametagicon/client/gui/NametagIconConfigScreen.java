package com.nametagicon.client.gui;

import com.nametagicon.client.config.NametagIconConfig;
import com.nametagicon.client.config.NametagIconConfig.IconPosition;
import com.nametagicon.client.texture.IconTextureManager;
import com.nametagicon.client.texture.IconTextureManager.ImportResult;
import com.nametagicon.client.texture.IconTextureManager.LocalIconEntry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public class NametagIconConfigScreen extends Screen {
    private final Screen parent;
    private final NametagIconConfig draft;
    private final AtomicBoolean fileDialogOpen = new AtomicBoolean(false);

    private List<LocalIconEntry> icons = new ArrayList<>();
    private int currentPage = 0;
    private int rowsPerPage = 4;

    private int contentWidth;
    private int leftX;
    private int leftWidth;
    private int rightX;
    private int rightWidth;
    private int previewY;
    private int bodyY;
    private int listStartY;
    private int rowStride = 24;

    private String statusMessage = "";
    private boolean statusError = false;
    private final List<RowRenderSlot> visibleSlots = new ArrayList<>();

    private record RowRenderSlot(LocalIconEntry entry, int x, int y, int width, int height) {
    }

    public NametagIconConfigScreen(Screen parent) {
        super(Text.translatable("screen.nametagicon.title"));
        this.parent = parent;
        this.draft = NametagIconConfig.get().copy();
    }

    @Override
    protected void init() {
        this.clearChildren();
        this.visibleSlots.clear();

        IconTextureManager manager = IconTextureManager.getInstance();
        manager.reloadLocalIcons();
        this.icons = manager.getLocalIcons();

        this.contentWidth = Math.min(500, this.width - 24);
        this.leftX = (this.width - this.contentWidth) / 2;
        this.leftWidth = (this.contentWidth - 12) / 2;
        this.rightX = this.leftX + this.leftWidth + 12;
        this.rightWidth = this.contentWidth - this.leftWidth - 12;

        this.previewY = 30;
        this.bodyY = this.height >= 310 ? 84 : 76;
        int footerY = this.height - 28;

        int controlStride = this.height >= 310 ? 22 : 20;
        int controlHeight = Math.min(20, controlStride - 2);

        // --- Left Column: Upload & Icon Library ---
        this.addDrawableChild(
            ButtonWidget.builder(Text.translatable("button.nametagicon.upload"), btn -> openFileChooser())
                .dimensions(this.leftX, this.bodyY, this.leftWidth, 20)
                .build()
        );

        int halfBtn = (this.leftWidth - 4) / 2;
        this.addDrawableChild(
            ButtonWidget.builder(Text.translatable("button.nametagicon.open_folder"), btn -> {
                NametagIconConfig.ensureDirectories();
                Util.getOperatingSystem().open(NametagIconConfig.getIconsDir().toFile());
            })
                .dimensions(this.leftX, this.bodyY + 23, halfBtn, 18)
                .build()
        );

        this.addDrawableChild(
            ButtonWidget.builder(Text.translatable("button.nametagicon.clear"), btn -> {
                this.draft.activeIconFile = "";
                setStatus(Text.translatable("status.nametagicon.cleared").getString(), false);
                this.init();
            })
                .dimensions(this.leftX + halfBtn + 4, this.bodyY + 23, this.leftWidth - halfBtn - 4, 18)
                .build()
        );

        this.listStartY = this.bodyY + 46;
        int paginationHeight = 20;
        int availableListHeight = Math.max(24, (footerY - 6 - paginationHeight) - this.listStartY);
        this.rowStride = 24;
        this.rowsPerPage = Math.max(1, availableListHeight / this.rowStride);

        int totalPages = Math.max(1, (int) Math.ceil(this.icons.size() / (double) this.rowsPerPage));
        this.currentPage = Math.max(0, Math.min(this.currentPage, totalPages - 1));

        int startIdx = this.currentPage * this.rowsPerPage;
        int endIdx = Math.min(this.icons.size(), startIdx + this.rowsPerPage);

        for (int i = startIdx; i < endIdx; i++) {
            LocalIconEntry entry = this.icons.get(i);
            int rowY = this.listStartY + (i - startIdx) * this.rowStride;
            int selectWidth = this.leftWidth - 22;
            boolean selected = entry.fileName().equals(this.draft.activeIconFile);

            String shortName = trimFileName(entry.fileName(), selectWidth - 68);
            String label = (selected ? "✓ " : "") + shortName + " [" + entry.resolutionLabel() + "]";

            this.addDrawableChild(
                ButtonWidget.builder(Text.literal("    " + label), btn -> {
                    this.draft.activeIconFile = entry.fileName();
                    setStatus(
                        Text.translatable("status.nametagicon.equipped", entry.fileName(), entry.resolutionLabel()).getString(),
                        false
                    );
                    this.init();
                })
                    .dimensions(this.leftX, rowY, selectWidth, 20)
                    .build()
            );

            this.addDrawableChild(
                ButtonWidget.builder(Text.literal("✕"), btn -> {
                    IconTextureManager.getInstance().deleteLocalIcon(entry.fileName());
                    if (entry.fileName().equals(this.draft.activeIconFile)) {
                        this.draft.activeIconFile = "";
                    }
                    setStatus(Text.translatable("status.nametagicon.deleted", entry.fileName()).getString(), false);
                    this.init();
                })
                    .dimensions(this.leftX + selectWidth + 2, rowY, 20, 20)
                    .build()
            );

            this.visibleSlots.add(new RowRenderSlot(entry, this.leftX, rowY, selectWidth, 20));
        }

        int pageBarY = footerY - 24;
        ButtonWidget prevBtn = ButtonWidget.builder(Text.literal("<"), btn -> {
            if (this.currentPage > 0) {
                this.currentPage--;
                this.init();
            }
        }).dimensions(this.leftX, pageBarY, 24, 18).build();
        prevBtn.active = this.currentPage > 0;
        this.addDrawableChild(prevBtn);

        ButtonWidget nextBtn = ButtonWidget.builder(Text.literal(">"), btn -> {
            if (this.currentPage < totalPages - 1) {
                this.currentPage++;
                this.init();
            }
        }).dimensions(this.leftX + this.leftWidth - 24, pageBarY, 24, 18).build();
        nextBtn.active = this.currentPage < totalPages - 1;
        this.addDrawableChild(nextBtn);

        // --- Right Column: Customization Controls ---
        int cy = this.bodyY;

        this.addDrawableChild(
            ButtonWidget.builder(getEnabledText(), btn -> {
                this.draft.enabled = !this.draft.enabled;
                btn.setMessage(getEnabledText());
            }).dimensions(this.rightX, cy, this.rightWidth, controlHeight).build()
        );
        cy += controlStride;

        this.addDrawableChild(
            ButtonWidget.builder(getPositionText(), btn -> {
                this.draft.position = (this.draft.position == IconPosition.LEFT)
                    ? IconPosition.RIGHT
                    : IconPosition.LEFT;
                btn.setMessage(getPositionText());
            }).dimensions(this.rightX, cy, this.rightWidth, controlHeight).build()
        );
        cy += controlStride;

        this.addDrawableChild(new IntSlider(
            this.rightX, cy, this.rightWidth, controlHeight,
            8, 18, this.draft.iconSize,
            val -> Text.translatable("option.nametagicon.size", val),
            val -> this.draft.iconSize = val
        ));
        cy += controlStride;

        this.addDrawableChild(new IntSlider(
            this.rightX, cy, this.rightWidth, controlHeight,
            1, 8, this.draft.iconGap,
            val -> Text.translatable("option.nametagicon.gap", val),
            val -> this.draft.iconGap = val
        ));
        cy += controlStride;

        this.addDrawableChild(new IntSlider(
            this.rightX, cy, this.rightWidth, controlHeight,
            -4, 4, this.draft.verticalOffset,
            val -> Text.translatable("option.nametagicon.vertical_offset", val > 0 ? "+" + val : String.valueOf(val)),
            val -> this.draft.verticalOffset = val
        ));
        cy += controlStride;

        this.addDrawableChild(
            ButtonWidget.builder(getBackgroundText(), btn -> {
                this.draft.renderBackground = !this.draft.renderBackground;
                btn.setMessage(getBackgroundText());
            }).dimensions(this.rightX, cy, this.rightWidth, controlHeight).build()
        );
        cy += controlStride;

        this.addDrawableChild(
            ButtonWidget.builder(getShowOwnText(), btn -> {
                this.draft.showOwnNametag = !this.draft.showOwnNametag;
                btn.setMessage(getShowOwnText());
            }).dimensions(this.rightX, cy, this.rightWidth, controlHeight).build()
        );
        cy += controlStride;

        this.addDrawableChild(
            ButtonWidget.builder(getSyncText(), btn -> {
                this.draft.multiplayerSync = !this.draft.multiplayerSync;
                btn.setMessage(getSyncText());
            }).dimensions(this.rightX, cy, this.rightWidth, controlHeight).build()
        );

        // --- Footer Buttons ---
        int footerBtnWidth = 110;
        int totalFooterWidth = footerBtnWidth * 2 + 8;
        int footerStartX = (this.width - totalFooterWidth) / 2;

        this.addDrawableChild(
            ButtonWidget.builder(Text.translatable("button.nametagicon.save"), btn -> {
                NametagIconConfig config = NametagIconConfig.get();
                config.copyFrom(this.draft);
                config.save();
                IconTextureManager.getInstance().syncOwnIconToServer();
                this.close();
            }).dimensions(footerStartX, footerY, footerBtnWidth, 20).build()
        );

        this.addDrawableChild(
            ButtonWidget.builder(Text.translatable("button.nametagicon.cancel"), btn -> this.close())
                .dimensions(footerStartX + footerBtnWidth + 8, footerY, footerBtnWidth, 20)
                .build()
        );
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        super.renderBackground(context, mouseX, mouseY, delta);

        // Preview Card
        int previewHeight = this.bodyY - this.previewY - 6;
        context.fill(this.leftX, this.previewY, this.leftX + this.contentWidth, this.previewY + previewHeight, 0xCC101724);
        drawBorder(context, this.leftX, this.previewY, this.contentWidth, previewHeight, 0xFF334155);

        // Left & Right Column Cards
        int cardBottom = this.height - 32;
        int cardTop = this.bodyY - 4;
        context.fill(this.leftX - 4, cardTop, this.leftX + this.leftWidth + 4, cardBottom, 0x77090D16);
        context.fill(this.rightX - 4, cardTop, this.rightX + this.rightWidth + 4, cardBottom, 0x77090D16);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);

        // Title & Subtitle
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 8, 0xFFFFFFFF);
        context.drawCenteredTextWithShadow(
            this.textRenderer,
            Text.translatable("screen.nametagicon.subtitle"),
            this.width / 2,
            19,
            0xFF94A3B8
        );

        // Live Nametag Preview (:icon: MyName)
        renderLivePreview(context);

        // Icon Thumbnails inside library buttons
        for (RowRenderSlot slot : this.visibleSlots) {
            if (slot.entry().textureId() != null) {
                int thumbSize = 14;
                int thumbX = slot.x() + 4;
                int thumbY = slot.y() + (slot.height() - thumbSize) / 2;
                context.drawTexture(
                    RenderPipelines.GUI_TEXTURED,
                    slot.entry().textureId(),
                    thumbX, thumbY,
                    0.0f, 0.0f,
                    thumbSize, thumbSize,
                    thumbSize, thumbSize
                );
            }
        }

        // Empty Library / Drag & Drop Hint
        if (this.icons.isEmpty()) {
            int centerX = this.leftX + this.leftWidth / 2;
            int centerY = this.listStartY + 14;
            context.drawCenteredTextWithShadow(
                this.textRenderer,
                Text.translatable("screen.nametagicon.empty_line1"),
                centerX, centerY, 0xFFCBD5E1
            );
            context.drawCenteredTextWithShadow(
                this.textRenderer,
                Text.translatable("screen.nametagicon.empty_line2"),
                centerX, centerY + 12, 0xFF64748B
            );
        }

        // Page indicator
        int totalPages = Math.max(1, (int) Math.ceil(this.icons.size() / (double) this.rowsPerPage));
        int pageBarY = this.height - 28 - 24;
        context.drawCenteredTextWithShadow(
            this.textRenderer,
            Text.literal((this.currentPage + 1) + " / " + totalPages),
            this.leftX + this.leftWidth / 2,
            pageBarY + 5,
            0xFFCBD5E1
        );

        // Status Feedback Message
        if (!this.statusMessage.isEmpty()) {
            int color = this.statusError ? 0xFFFF6B6B : 0xFF4ADE80;
            context.drawCenteredTextWithShadow(
                this.textRenderer,
                Text.literal(this.statusMessage),
                this.width / 2,
                this.height - 40,
                color
            );
        }
    }

    private void renderLivePreview(DrawContext context) {
        int previewHeight = this.bodyY - this.previewY - 6;
        int centerX = this.leftX + this.contentWidth / 2;
        int centerY = this.previewY + previewHeight / 2;

        String playerName = "MyName";
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.getSession() != null && client.getSession().getUsername() != null) {
            playerName = client.getSession().getUsername();
        }

        LocalIconEntry active = IconTextureManager.getInstance().getLocalIcon(this.draft.activeIconFile);
        boolean showIcon = this.draft.enabled && active != null && active.textureId() != null;

        int textWidth = this.textRenderer.getWidth(playerName);
        int textX = centerX - textWidth / 2;
        int textY = centerY - 4;

        if (this.draft.renderBackground) {
            context.fill(textX - 2, textY - 2, textX + textWidth + 2, textY + 10, 0x66000000);
        }
        context.drawTextWithShadow(this.textRenderer, playerName, textX, textY, 0xFFFFFFFF);

        if (showIcon) {
            int size = this.draft.iconSize;
            int gap = this.draft.iconGap;
            int iconX = (this.draft.position == IconPosition.LEFT)
                ? (textX - gap - size)
                : (textX + textWidth + gap);
            int iconY = textY + (8 - size) / 2 + this.draft.verticalOffset;

            if (this.draft.renderBackground) {
                context.fill(iconX - 1, iconY - 1, iconX + size + 1, iconY + size + 1, 0x66000000);
            }
            context.drawTexture(
                RenderPipelines.GUI_TEXTURED,
                active.textureId(),
                iconX, iconY,
                0.0f, 0.0f,
                size, size,
                size, size
            );
        }

        // Corner preview label
        context.drawTextWithShadow(
            this.textRenderer,
            Text.translatable("screen.nametagicon.preview"),
            this.leftX + 6,
            this.previewY + 4,
            0xFF64748B
        );
    }

    @Override
    public void onFilesDropped(List<Path> paths) {
        super.onFilesDropped(paths);
        if (paths == null || paths.isEmpty()) {
            return;
        }
        handleImportPath(paths.get(0));
    }

    private void openFileChooser() {
        if (!this.fileDialogOpen.compareAndSet(false, true)) {
            return;
        }
        Thread pickerThread = new Thread(() -> {
            String selectedPath = null;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                PointerBuffer filters = stack.mallocPointer(1);
                filters.put(stack.UTF8("*.png"));
                filters.flip();
                String defaultPath = NametagIconConfig.getIconsDir().toAbsolutePath().toString();
                selectedPath = TinyFileDialogs.tinyfd_openFileDialog(
                    "Select Nametag Icon PNG (16x16 - 256x256)",
                    defaultPath,
                    filters,
                    "PNG Images (*.png)",
                    false
                );
            } catch (Throwable t) {
                final String err = t.getMessage();
                MinecraftClient.getInstance().execute(() -> {
                    this.fileDialogOpen.set(false);
                    setStatus("File picker unavailable (" + err + "). Drag & drop a PNG onto this window.", true);
                });
                return;
            }

            final String finalSelection = selectedPath;
            MinecraftClient.getInstance().execute(() -> {
                this.fileDialogOpen.set(false);
                if (finalSelection != null && !finalSelection.isBlank()) {
                    handleImportPath(Path.of(finalSelection));
                }
            });
        }, "NametagIcon-FilePicker");
        pickerThread.setDaemon(true);
        pickerThread.start();
    }

    private void handleImportPath(Path path) {
        ImportResult result = IconTextureManager.getInstance().importIconFile(path);
        if (result.success() && result.entry() != null) {
            this.draft.activeIconFile = result.entry().fileName();
            this.draft.enabled = true;
            setStatus(result.message(), false);
            this.init();
        } else {
            setStatus(result.message(), true);
        }
    }

    private void setStatus(String message, boolean isError) {
        this.statusMessage = message != null ? message : "";
        this.statusError = isError;
    }

    @Override
    public void close() {
        if (this.client != null) {
            this.client.setScreen(this.parent);
        }
    }

    private Text getEnabledText() {
        return Text.translatable(this.draft.enabled ? "option.nametagicon.enabled.on" : "option.nametagicon.enabled.off");
    }

    private Text getPositionText() {
        return Text.translatable(
            this.draft.position == IconPosition.LEFT
                ? "option.nametagicon.position.left"
                : "option.nametagicon.position.right"
        );
    }

    private Text getBackgroundText() {
        return Text.translatable(
            this.draft.renderBackground
                ? "option.nametagicon.background.on"
                : "option.nametagicon.background.off"
        );
    }

    private Text getShowOwnText() {
        return Text.translatable(
            this.draft.showOwnNametag
                ? "option.nametagicon.show_own.on"
                : "option.nametagicon.show_own.off"
        );
    }

    private Text getSyncText() {
        return Text.translatable(
            this.draft.multiplayerSync
                ? "option.nametagicon.sync.on"
                : "option.nametagicon.sync.off"
        );
    }

    private String trimFileName(String name, int maxPixelWidth) {
        if (this.textRenderer.getWidth(name) <= maxPixelWidth) {
            return name;
        }
        String trimmed = name;
        while (trimmed.length() > 4 && this.textRenderer.getWidth(trimmed + "...") > maxPixelWidth) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed + "...";
    }

    private static void drawBorder(DrawContext context, int x, int y, int w, int h, int color) {
        context.fill(x, y, x + w, y + 1, color);
        context.fill(x, y + h - 1, x + w, y + h, color);
        context.fill(x, y, x + 1, y + h, color);
        context.fill(x + w - 1, y, x + w, y + h, color);
    }

    private static class IntSlider extends SliderWidget {
        private final int min;
        private final int max;
        private final java.util.function.IntFunction<Text> labelFactory;
        private final java.util.function.IntConsumer onChanged;

        public IntSlider(
            int x, int y, int width, int height,
            int min, int max, int initialValue,
            java.util.function.IntFunction<Text> labelFactory,
            java.util.function.IntConsumer onChanged
        ) {
            super(x, y, width, height, Text.empty(), (double) (initialValue - min) / (double) Math.max(1, max - min));
            this.min = min;
            this.max = max;
            this.labelFactory = labelFactory;
            this.onChanged = onChanged;
            this.updateMessage();
        }

        private int currentValue() {
            return Math.max(this.min, Math.min(this.max, (int) Math.round(this.min + this.value * (this.max - this.min))));
        }

        @Override
        protected void updateMessage() {
            this.setMessage(this.labelFactory.apply(currentValue()));
        }

        @Override
        protected void applyValue() {
            this.onChanged.accept(currentValue());
        }
    }
}
