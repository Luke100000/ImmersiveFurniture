package net.conczin.immersive_furniture.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import net.conczin.immersive_furniture.Common;
import net.conczin.immersive_furniture.client.gui.widgets.LegacyImageButton;
import net.conczin.immersive_furniture.client.gui.widgets.StateImageButton;
import net.conczin.immersive_furniture.client.model.DynamicAtlas;
import net.conczin.immersive_furniture.client.model.FurnitureModelFactory;
import net.conczin.immersive_furniture.config.Config;
import net.conczin.immersive_furniture.data.FurnitureData;
import net.conczin.immersive_furniture.data.FurnitureDataManager;
import net.conczin.immersive_furniture.data.api.API;
import net.conczin.immersive_furniture.data.api.Auth;
import net.conczin.immersive_furniture.data.api.responses.*;
import net.conczin.immersive_furniture.data.api.types.LiteContent;
import net.conczin.immersive_furniture.item.Items;
import net.conczin.immersive_furniture.network.Network;
import net.conczin.immersive_furniture.network.c2s.CraftRequest;
import net.conczin.immersive_furniture.utils.Utils;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static net.conczin.immersive_furniture.client.gui.components.SettingsComponent.TAGS;
import static net.conczin.immersive_furniture.data.api.API.request;

public class ArtisansWorkstationLibraryScreen extends ArtisansWorkstationScreen {
    static final Component SEARCH_TITLE = Component.translatable("itemGroup.search");
    static final Component SEARCH_HINT = Component.translatable("gui.recipebook.search_hint").withStyle(ChatFormatting.ITALIC).withStyle(ChatFormatting.GRAY);
    static final Component LIBRARY_SEARCH_HINT = Component.translatable("gui.immersive_furniture.search.hint").withStyle(ChatFormatting.ITALIC).withStyle(ChatFormatting.GRAY);
    static final int SEARCH_DEBOUNCE_MS = 300;
    static final int ENTRIES_PER_PAGE = 8;

    public enum Tab {
        LOCAL,
        GLOBAL,
        FAVORITES,
        SUBMISSIONS,
    }

    public enum SortingMode {
        DATE(88),
        LIKES(66),
        RECOMMENDATIONS(154),
        HOT(176),
        POPULAR(198);

        private final int u;

        SortingMode(int u) {
            this.u = u;
        }

        public SortingMode cycle() {
            return switch (this) {
                case DATE -> LIKES;
                case LIKES -> RECOMMENDATIONS;
                case RECOMMENDATIONS -> HOT;
                case HOT -> POPULAR;
                case POPULAR -> DATE;
            };
        }

        public int getU() {
            return u;
        }

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private boolean uploading = false;
    private boolean awaitingAuthentication = false;
    private boolean awaitingSearch = false;
    private boolean shouldSearch = true;
    private String lastSearch = "";
    private long searchDebounceUntil = 0;
    private EditBox searchBox;
    private int similarTo = -1;
    private String similarToName = "";

    private boolean authenticating;
    private boolean isBrowserOpen = false;
    private boolean authenticated = false;

    private SortingMode order = SortingMode.RECOMMENDATIONS;
    private String tagFilter = "miscellaneous";

    Tab tab = Tab.GLOBAL;
    int page = 0;

    List<ResourceLocation> furniture = new LinkedList<>();
    List<ResourceLocation> localFiles;

    Map<ResourceLocation, LiteContent> libraryContents = new HashMap<>();

    ResourceLocation selected = null;

    int lastMouseX;
    int lastMouseY;

    float previewYaw = 0.0f;
    float previewPitch = 0.0f;

    public ArtisansWorkstationLibraryScreen() {
        super();

        localFiles = FurnitureDataManager.getLocalFiles();

        // Check if the player is still authenticated
        authenticating = Auth.loadToken() != null;

        // Just in case a few jobs failed
        FurnitureDataManager.REQUESTED_DATA.clear();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        super.init();

        addWindowSizeButton();

        if (selected == null) {
            // Tabs
            int w = (windowWidth - 4) / 4;
            int x = leftPos;
            for (Tab tab : Tab.values()) {
                String text = "gui.immersive_furniture.tab." + tab.name().toLowerCase(Locale.ROOT);
                addRenderableWidget(
                        Button.builder(Component.translatable(text), b -> this.setTab(tab))
                                .bounds(x + 2, topPos - 19, w, 20)
                                .tooltip(Tooltip.create(Component.translatable(text + ".hint")))
                                .build()
                ).active = tab != this.tab;
                x += w;
            }

            // Search box
            int searchWidth = windowWidth - 64 - 12 - (similarTo == -1 ? 0 : 14);
            searchBox = new EditBox(font, leftPos + 5, topPos + 5, searchWidth, font.lineHeight + 3, SEARCH_TITLE);
            searchBox.setMaxLength(50);
            searchBox.setVisible(true);
            searchBox.setValue(lastSearch);
            searchBox.setHint(getSearchHint());
            searchBox.setResponder(s -> {
                if (!s.equals(lastSearch)) {
                    lastSearch = s;
                    page = 0;
                    shouldSearch = true;
                    searchDebounceUntil = System.currentTimeMillis() + SEARCH_DEBOUNCE_MS;
                }
            });
            addRenderableWidget(searchBox);
            setInitialFocus(searchBox);

            // Leave the similar furniture view
            if (similarTo != -1) {
                addRenderableWidget(
                        Button.builder(Component.literal("×"), b -> {
                                    similarTo = -1;
                                    page = 0;
                                    shouldSearch = true;
                                    init();
                                })
                                .bounds(leftPos + 5 + searchWidth + 2, topPos + 5, 12, 12)
                                .tooltip(Tooltip.create(Component.translatable("gui.immersive_furniture.similar.clear")))
                                .build()
                );
            }

            // Tags
            int i = 0;
            int tx = leftPos + 4;
            for (String tag : TAGS) {
                addToggleButton(tx, topPos + 18, 16, i * 16, 224, "gui.immersive_furniture.tag." + tag.toLowerCase(Locale.ROOT), b -> {
                    tagFilter = tag;
                    shouldSearch = true;
                    b.setEnabled(true);
                }).setEnabled(tag.equals(tagFilter));
                tx += 17;
                i++;
            }

            int y = topPos + windowHeight - 25;

            // Sort, similar furniture is always sorted by similarity
            SortingMode[] modes = SortingMode.values();
            boolean showAllModes = leftPos + 3 + modes.length * 23 + 4 <= leftPos + windowWidth / 2 - 24 - 6;
            if (similarTo == -1 && showAllModes) {
                int sx = leftPos + 3;
                for (SortingMode mode : modes) {
                    addToggleButton(sx, y, 22, mode.getU(), 114, "gui.immersive_furniture.sort." + mode.key(), b -> {
                        order = mode;
                        shouldSearch = true;
                        init();
                    }).setEnabled(mode != order);
                    sx += 23;
                }
            } else if (similarTo == -1) {
                addRenderableWidget(
                        new LegacyImageButton(leftPos + 3, y, 22, 22, order.getU(), 114, 22, TEXTURE, TEXTURE_SIZE, TEXTURE_SIZE, b -> {
                            order = order.cycle();
                            shouldSearch = true;
                            init();
                        })
                ).setTooltip(Tooltip.create(Component.translatable("gui.immersive_furniture.sort." + order.key())));
            }

            // Page buttons
            addRenderableWidget(
                    new LegacyImageButton(leftPos + windowWidth / 2 - 24 - 6, y + 4, 12, 15, 193, 0, 15, TEXTURE, TEXTURE_SIZE, TEXTURE_SIZE, b -> {
                        page = Math.max(0, page - 1);
                        shouldSearch = true;
                        init();
                    })
            );
            addRenderableWidget(
                    new LegacyImageButton(leftPos + windowWidth / 2 + 24 - 6, y + 4, 12, 15, 180, 0, 15, TEXTURE, TEXTURE_SIZE, TEXTURE_SIZE, b -> {
                        page += 1;
                        shouldSearch = true;
                        init();
                    })
            );

            // Website
            addButton(leftPos + windowWidth - 104, topPos + windowHeight - 22, 16, 48, 160, "gui.immersive_furniture.website", () -> {
                try {
                    Util.getPlatform().openUri(Config.getInstance().immersiveLibraryUrl + "/furniture");
                } catch (Exception e) {
                    Common.logger.error(e);
                }
            });

            // Login
            MutableComponent text = Component.translatable(authenticated || authenticating ? "gui.immersive_furniture.logout" : "gui.immersive_furniture.login");
            addRenderableWidget(
                    Button.builder(text, b -> {
                                if (authenticated || authenticating) {
                                    // Delete the token and log out
                                    Auth.clearToken();
                                    authenticated = false;
                                    authenticating = false;
                                    init();
                                } else {
                                    // URL popup
                                    String authUrl = Auth.authenticate(getPlayerName());
                                    authenticating = true;
                                    isBrowserOpen = true;
                                    Minecraft.getInstance().setScreen(new AuthLinkScreen(authUrl));
                                }
                            })
                            .bounds(leftPos + windowWidth - 64 - 4, topPos + 4, 64, 20)
                            .tooltip(Tooltip.create(Component.translatable("gui.immersive_furniture.login.tooltip")))
                            .build()
            );

            // Create button
            addRenderableWidget(
                    Button.builder(Component.translatable("gui.immersive_furniture.create"), b -> {
                                if (minecraft != null) {
                                    FurnitureData data = new FurnitureData();
                                    data.name = "";
                                    minecraft.setScreen(new ArtisansWorkstationEditorScreen(data));
                                }
                            })
                            .bounds(leftPos + windowWidth - 64 - 4, topPos + windowHeight - 24, 64, 20)
                            .tooltip(Tooltip.create(Component.translatable("gui.immersive_furniture.create.hint")))
                            .build()
            );
        } else {
            int y = topPos + windowHeight - 25;
            boolean local = selected.getNamespace().equals("local");
            boolean canDelete = tab == Tab.SUBMISSIONS || tab == Tab.LOCAL;
            boolean canReport = tab == Tab.GLOBAL;

            // Center the visible buttons, 25 pixels apart
            int buttons = 2 + (canDelete ? 1 : 0) + (local ? 0 : 1) + (canReport ? 1 : 0);
            int x = leftPos + windowWidth / 2 - (buttons * 25 - 3) / 2;

            // Favorite
            LiteContent content = libraryContents.get(selected);
            if (!local) {
                addToggleButton(x, y, 22, 0, 114, "gui.immersive_furniture.favorite", b -> {
                    if (authenticated) {
                        FurnitureData model = FurnitureDataManager.getData(selected);
                        if (model != null) {
                            boolean like = b.isEnabled();
                            request(like ? API.HttpMethod.POST : API.HttpMethod.DELETE, "v1/like/furniture/" + model.contentid);
                            if (content != null) {
                                libraryContents.put(selected, withLiked(content, like));
                            }
                            b.setEnabled(!like);
                        }
                    } else {
                        setError("gui.immersive_furniture.login_required");
                    }
                }).setEnabled(content != null ? !content.is_liked() : tab != Tab.FAVORITES);
            }

            // Publish
            if (local) {
                addButton(x, y, 22, 22 * 6, 114, "gui.immersive_furniture.publish", () -> {
                    if (authenticated) {
                        FurnitureData model = FurnitureDataManager.getData(selected);
                        if (model != null) {
                            publish(model);
                        }
                    } else {
                        setError("gui.immersive_furniture.login_required");
                    }
                });
            }
            x += 25;

            // Delete
            if (canDelete) {
                addButton(x, y, 22, 22 * 2, 114, "gui.immersive_furniture.delete", this::delete);
                x += 25;
            }

            // Modify
            addButton(x, y, 22, 22, 114, "gui.immersive_furniture.modify", () -> {
                FurnitureData data = FurnitureDataManager.getData(selected);
                if (minecraft != null && data != null) {
                    minecraft.setScreen(new ArtisansWorkstationEditorScreen(new FurnitureData(data)));
                }
            });
            x += 25;

            // Similar
            if (!local) {
                addButton(x, y, 22, 22 * 10, 114, "gui.immersive_furniture.similar", () -> {
                    FurnitureData data = FurnitureDataManager.getData(selected);
                    if (data != null) {
                        similarTo = data.contentid;
                        similarToName = data.name;
                        selected = null;
                        tab = Tab.GLOBAL;
                        page = 0;
                        shouldSearch = true;
                        init();
                    }
                });
                x += 25;
            }

            // Report
            if (canReport) {
                addToggleButton(x, y, 22, 22 * 5, 114, "gui.immersive_furniture.report", b -> {
                    if (authenticated) {
                        FurnitureData model = FurnitureDataManager.getData(selected);
                        if (model != null) {
                            boolean report = !b.isEnabled();
                            request(report ? API.HttpMethod.POST : API.HttpMethod.DELETE, "v1/report/furniture/" + model.contentid + "/DEFAULT");
                            if (content != null) {
                                if (report) {
                                    content.reports().add("DEFAULT");
                                } else {
                                    content.reports().remove("DEFAULT");
                                }
                            }
                            b.setEnabled(report);
                        }
                    } else {
                        setError("gui.immersive_furniture.login_required");
                    }
                }).setEnabled(content != null && content.reports().contains("DEFAULT"));
            }

            // Close
            addRenderableWidget(
                    Button.builder(Component.translatable("gui.immersive_furniture.back"), b -> {
                                selected = null;
                                init();
                            })
                            .bounds(leftPos + 4, topPos + windowHeight - 24, 64, 20)
                            .build()
            );

            // Craft
            addRenderableWidget(
                    Button.builder(Component.translatable("gui.immersive_furniture.craft"), b -> {
                                FurnitureData data = FurnitureDataManager.getData(selected);
                                if (data == null) {
                                    return;
                                }
                                Network.sendToServer(new CraftRequest(data, holdingShift()));
                                if (!holdingCtrl() && !holdingShift()) {
                                    Minecraft.getInstance().setScreen(null);
                                }
                            })
                            .bounds(leftPos + windowWidth - 68, topPos + windowHeight - 24, 64, 20)
                            .tooltip(Tooltip.create(Component.translatable("gui.immersive_furniture.craft.hint")))
                            .build()
            );
        }
    }

    private static LiteContent withLiked(LiteContent c, boolean liked) {
        return new LiteContent(c.content_id(), c.user_id(), c.username(), c.likes() + Boolean.compare(liked, c.is_liked()), c.tags(), c.title(), c.version(), c.created_at(), c.updated_at(), liked, c.reports());
    }

    private static Component getLikes(LiteContent c) {
        return Component.literal("❤ %s".formatted(c.likes())).withStyle(ChatFormatting.GRAY);
    }

    private static String formatDate(long timestamp) {
        return DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withZone(ZoneId.systemDefault()).format(Instant.ofEpochSecond(timestamp));
    }

    private void addWindowSizeButton() {
        Component text = getWindowSizeTooltip();
        StateImageButton button = new StateImageButton(
                leftPos + windowWidth - 86, topPos + windowHeight - 22, 16, 16,
                160 + windowSize.ordinal() * 16, 224, TEXTURE, TEXTURE_SIZE, TEXTURE_SIZE,
                b -> {
                    cycleWindowSize();
                    init();
                }, text
        );
        button.setEnabled(false);
        button.setTooltip(Tooltip.create(text));
        addRenderableWidget(button);
    }

    private void delete() {
        if (lastCriticalActionAttempt + 5000 > System.currentTimeMillis()) {
            clearError();
            if (tab == Tab.SUBMISSIONS) {
                FurnitureData model = FurnitureDataManager.getData(selected);
                if (model != null) {
                    request(API.HttpMethod.DELETE, "v1/content/furniture/" + model.contentid);
                } else {
                    setError("gui.immersive_furniture.delete_failed");
                }
            } else {
                FurnitureDataManager.deleteLocalFile(selected);
                localFiles = FurnitureDataManager.getLocalFiles();
                shouldSearch = true;
            }
            selected = null;
            init();
        } else {
            lastCriticalActionAttempt = System.currentTimeMillis();
            setError("gui.immersive_furniture.delete_confirm");
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        super.renderBackground(graphics, mouseX, mouseY, delta);

        if (selected == null) {
            drawRectangle(graphics, leftPos, topPos, windowWidth, 38);
            drawRectangle(graphics, leftPos, topPos + windowHeight - 28, windowWidth, 28);
        } else {
            // Background
            drawRectangle(graphics, leftPos, topPos, windowWidth, windowHeight - 28, 0, 48);
            drawRectangle(graphics, leftPos, topPos + windowHeight - 28, windowWidth, 28);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        this.lastMouseX = mouseX;
        this.lastMouseY = mouseY;

        super.render(graphics, mouseX, mouseY, delta);

        List<Component> tooltip = null;

        if (selected == null) {
            search();

            // Background
            for (int x = 0; x < 4; x++) {
                for (int y = 0; y < 2; y++) {
                    int i = x + y * 4;
                    int tileLeft = getTileLeft(x);
                    int tileTop = getTileTop(y);
                    int tileWidth = getTileRight(x) - tileLeft;
                    int tileHeight = getTileBottom(y) - tileTop;
                    boolean hovered = isTileHovered(x, y) && i < furniture.size();
                    drawRectangle(graphics, tileLeft, tileTop, tileWidth, tileHeight, 0, hovered ? 96 : 48);

                    if (i < furniture.size()) {
                        FurnitureData data = FurnitureDataManager.getData(furniture.get(i));
                        if (data != null) {
                            float rot = (float) (hovered ? (System.currentTimeMillis() % 10000) / 10000.0f * Math.PI * 2.0f : -Math.PI / 4 * 3);
                            // Fit the inside of the tile, its frame is 6 pixels wide
                            renderModel(graphics, data, tileLeft + tileWidth / 2.0, tileTop + tileHeight / 2.0, tileWidth - 12, tileHeight - 12, rot, (float) (-Math.PI / 4), false);

                            if (hovered) {
                                tooltip = data.getTooltip(Screen.hasShiftDown());
                                tooltip.add(0, Component.literal(data.name).withStyle(ChatFormatting.BOLD));

                                LiteContent content = libraryContents.get(furniture.get(i));
                                if (content != null) {
                                    tooltip.add(2, getLikes(content));
                                    if (Screen.hasShiftDown()) {
                                        tooltip.add(Component.translatable("gui.immersive_furniture.published", formatDate(content.created_at())).withStyle(ChatFormatting.DARK_GRAY));
                                    }
                                }
                            }
                        }
                    }
                }
            }

            graphics.drawCenteredString(font, String.valueOf(page + 1), leftPos + windowWidth / 2, topPos + windowHeight - 17, 0xFFFFFF);

            // Not every furniture has enough likes or a preview to find neighbours
            if (similarTo != -1 && furniture.isEmpty() && !shouldSearch && !awaitingSearch) {
                graphics.drawCenteredString(font, Component.translatable("gui.immersive_furniture.similar.empty"), leftPos + windowWidth / 2, topPos + windowHeight / 2, 0xAAAAAA);
            }

            // The edit box hides its hint while focused, but it's focused by default
            if (searchBox.isFocused() && searchBox.getValue().isEmpty()) {
                graphics.drawString(font, getSearchHint(), searchBox.getX() + 4, searchBox.getY() + (searchBox.getHeight() - 8) / 2, 0xFFFFFF);
            }

            // Search syntax cheat sheet, local files are only filtered by name
            if (tooltip == null && tab != Tab.LOCAL && searchBox.isMouseOver(mouseX, mouseY)) {
                tooltip = Arrays.stream(Component.translatable("gui.immersive_furniture.search.tooltip").getString().split("\n"))
                        .map(line -> (Component) Component.literal(line))
                        .toList();
            }
        } else {
            FurnitureData data = FurnitureDataManager.getData(selected);

            if (data != null) {
                graphics.pose().pushPose();
                graphics.pose().translate(0, 0, 1024);
                graphics.enableScissor(leftPos + 6, topPos + 6, leftPos + windowWidth - 6, topPos + windowHeight - 28 - 6);
                renderModel(graphics, data, leftPos + windowWidth / 2.0, topPos + (windowHeight - 28) / 2.0, windowWidth - 12, windowHeight - 28 - 12, previewYaw, previewPitch, true);
                graphics.flush();
                graphics.disableScissor();

                // Title and author
                graphics.drawString(font, data.name, leftPos + 8, topPos + 8, 0xFFFFFF);
                graphics.drawString(font, Component.translatable("gui.immersive_furniture.author", data.author).withStyle(ChatFormatting.ITALIC).withStyle(ChatFormatting.GRAY), leftPos + 8, topPos + 18, 0xFFFFFF);

                // Likes
                LiteContent content = libraryContents.get(selected);
                if (content != null) {
                    graphics.drawString(font, getLikes(content), leftPos + 8, topPos + 28, 0xFFFFFF);
                }

                // Icon and cost
                graphics.pose().translate(leftPos + windowWidth, topPos + windowHeight - 28, 0);
                graphics.pose().scale(1.5f, 1.5f, 1.5f);
                MutableComponent cost = Component.literal(String.valueOf(data.getCost()));
                graphics.drawString(font, cost, -font.width(cost) - 26, -17, 0xFFFFFF);
                graphics.renderFakeItem(Items.CRAFTING_MATERIAL.getDefaultInstance(), -22, -22);
                graphics.pose().popPose();

                // Material tooltip
                if (lastMouseX >= leftPos + windowWidth - 32 - 6 && lastMouseX < leftPos + windowWidth - 6 && lastMouseY >= topPos + windowHeight - 32 - 32 && lastMouseY < topPos + windowHeight - 32 && data.getCost() > 0) {
                    tooltip = Items.CRAFTING_MATERIAL.getDefaultInstance().getTooltipLines(Item.TooltipContext.of((Level) null), null, TooltipFlag.Default.NORMAL);
                }
            }
        }

        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 1024);

        if (authenticating) {
            tickAuthentication();

            // Auth hint
            if (isBrowserOpen) {
                drawTextBox(graphics, Component.translatable("gui.immersive_furniture.authenticating_browser"));
            } else {
                drawTextBox(graphics, Component.translatable("gui.immersive_furniture.authenticating").append(Component.literal(" " + ".".repeat((int) (System.currentTimeMillis() / 500 % 4)))));
            }
        }

        if (tooltip != null) {
            graphics.renderTooltip(font, tooltip, Optional.empty(), lastMouseX, lastMouseY);
        }

        graphics.pose().popPose();

        renderError(graphics, selected == null ? height / 2 : topPos + 9);

        graphics.pose().translate(0, 0, 1024);
    }

    private boolean isTileHovered(int x, int y) {
        return lastMouseX >= getTileLeft(x) && lastMouseX < getTileRight(x) &&
               lastMouseY >= getTileTop(y) && lastMouseY < getTileBottom(y);
    }

    private int getTileLeft(int x) {
        return leftPos + x * windowWidth / 4;
    }

    private int getTileRight(int x) {
        return leftPos + (x + 1) * windowWidth / 4;
    }

    private int getTileTop(int y) {
        return topPos + 38 + y * getGridHeight() / 2;
    }

    private int getTileBottom(int y) {
        return topPos + 38 + (y + 1) * getGridHeight() / 2;
    }

    private int getGridHeight() {
        return windowHeight - 38 - 28;
    }

    private boolean holdingShift() {
        long window = Minecraft.getInstance().getWindow().getWindow();
        return InputConstants.isKeyDown(window, 340) || InputConstants.isKeyDown(window, 344);
    }

    private boolean holdingCtrl() {
        long window = Minecraft.getInstance().getWindow().getWindow();
        return InputConstants.isKeyDown(window, 341) || InputConstants.isKeyDown(window, 345);
    }

    protected ImageButton addButton(int x, int y, int size, int u, int v, String tooltip, Runnable clicked) {
        ImageButton button = addRenderableWidget(
                new LegacyImageButton(x, y, size, size, u, v, size, TEXTURE, TEXTURE_SIZE, TEXTURE_SIZE,
                        b -> clicked.run(),
                        tooltip == null ? Component.literal("") : Component.translatable(tooltip))
        );

        if (tooltip != null) {
            button.setTooltip(Tooltip.create(Component.translatable(tooltip)));
        }

        return button;
    }

    protected StateImageButton addToggleButton(int x, int y, int size, int u, int v, String tooltip, Consumer<StateImageButton> clicked) {
        StateImageButton button = addRenderableWidget(
                new StateImageButton(x, y, size, size, u, v, TEXTURE, TEXTURE_SIZE, TEXTURE_SIZE,
                        b -> clicked.accept((StateImageButton) b),
                        tooltip == null ? Component.literal("") : Component.translatable(tooltip))
        );

        if (tooltip != null) {
            button.setTooltip(Tooltip.create(Component.translatable(tooltip)));
        }

        return button;
    }

    private void tickAuthentication() {
        if (awaitingAuthentication) return;
        awaitingAuthentication = true;
        CompletableFuture.runAsync(() -> {
            try {
                Response response = Auth.hasToken() ? request(API.HttpMethod.GET, IsAuthResponse.class, "v1/auth") : null;
                if (response instanceof IsAuthResponse authResponse) {
                    if (authResponse.authenticated()) {
                        authenticated = true;
                        authenticating = false;
                        isBrowserOpen = false;

                        clearError();
                        Minecraft.getInstance().execute(this::init);

                        // Token accepted, save
                        Auth.saveToken();
                    } else {
                        // Token rejected, delete file
                        Auth.clearToken();

                        // If the browser is open, the user is still authenticating
                        if (!isBrowserOpen) {
                            setError("gui.immersive_furniture.is_auth_failed");
                            authenticating = false;
                        }
                    }
                } else {
                    // Connection or server error
                    if (response instanceof ErrorResponse errorResponse) {
                        Common.logger.warn("Failed to check authentication: {} {}", errorResponse.code(), errorResponse.message());
                    } else {
                        Common.logger.warn("Failed to check authentication: unexpected response {}", response);
                    }
                    setError("gui.immersive_furniture.is_auth_failed");
                    authenticating = false;
                    isBrowserOpen = false;
                }
                Thread.sleep(2000);
            } catch (Exception e) {
                Common.logger.error("Failed to authenticate!", e);
            } finally {
                awaitingAuthentication = false;
            }
        });
    }

    private class AuthLinkScreen extends ConfirmLinkScreen {
        private final String authUrl;

        private AuthLinkScreen(String authUrl) {
            super(confirmed -> {
                    }, Component.translatable("gui.immersive_furniture.auth_link.title"),
                    Component.translatable("gui.immersive_furniture.auth_link.message"),
                    authUrl,
                    CommonComponents.GUI_CANCEL,
                    true);
            this.authUrl = authUrl;
        }

        @Override
        protected void addButtons(int y) {
            addRenderableWidget(Button.builder(Component.translatable("chat.link.open"), button -> {
                Util.getPlatform().openUri(authUrl);
                Minecraft.getInstance().setScreen(ArtisansWorkstationLibraryScreen.this);
            }).bounds(width / 2 - 50 - 105, y, 100, 20).build());
            addRenderableWidget(Button.builder(Component.translatable("chat.copy"), button -> {
                copyToClipboard();
                Minecraft.getInstance().setScreen(ArtisansWorkstationLibraryScreen.this);
            }).bounds(width / 2 - 50, y, 100, 20).build());
            addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> cancelAuthentication()).bounds(width / 2 - 50 + 105, y, 100, 20).build());
        }

        @Override
        public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
            if (keyCode == 256) {
                cancelAuthentication();
                return true;
            }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }

        private void cancelAuthentication() {
            Auth.clearToken();
            authenticated = false;
            authenticating = false;
            isBrowserOpen = false;
            Minecraft.getInstance().setScreen(ArtisansWorkstationLibraryScreen.this);
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // Pasting a furniture link opens it
        if (Screen.isPaste(keyCode) && minecraft != null && openLink(minecraft.keyboardHandler.getClipboard())) {
            return true;
        }

        // Enter searches right away
        if (selected == null && searchBox.isFocused() && (keyCode == InputConstants.KEY_RETURN || keyCode == InputConstants.KEY_NUMPADENTER)) {
            searchDebounceUntil = 0;
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (selected == null) {
            for (int x = 0; x < 4; x++) {
                for (int y = 0; y < 2; y++) {
                    int index = x + y * 4;
                    if (index < furniture.size() && isTileHovered(x, y)) {
                        setSelected(furniture.get(index));
                        init();
                        return true;
                    }
                }
            }
        }

        boolean handled = super.mouseClicked(mouseX, mouseY, button);

        // Buttons that rebuild the screen would keep the focus on their removed widget
        if (selected == null && getFocused() != null && !children().contains(getFocused())) {
            setFocused(searchBox);
        }

        return handled;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (selected != null) {
            if (button == 0) {
                previewYaw += (float) (dragX * 0.015f);
                previewPitch -= (float) (dragY * 0.015f);
            }
            return true;
        }

        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    private boolean openLink(String text) {
        String host = Config.getInstance().immersiveLibraryUrl.replaceFirst("^\\w+://", "").replaceFirst("/+$", "");
        Matcher matcher = Pattern.compile(Pattern.quote(host) + "/furniture/(\\d{1,9})\\b").matcher(text);
        if (!matcher.find()) return false;

        tab = Tab.GLOBAL;
        page = 0;
        similarTo = -1;
        shouldSearch = true;
        setSelected(ResourceLocation.fromNamespaceAndPath("library", matcher.group(1)));
        init();
        return true;
    }

    public void setSelected(ResourceLocation location) {
        this.selected = location;
        previewYaw = (float) (-Math.PI / 4 * 3);
        previewPitch = (float) (-Math.PI / 4);
    }

    private Component getSearchHint() {
        if (similarTo != -1) {
            return Component.translatable("gui.immersive_furniture.similar_to", similarToName).withStyle(ChatFormatting.ITALIC).withStyle(ChatFormatting.GRAY);
        }
        return tab == Tab.LOCAL ? SEARCH_HINT : LIBRARY_SEARCH_HINT;
    }

    public void setTab(Tab tab) {
        this.tab = tab;
        this.page = 0;
        this.similarTo = -1;
        this.shouldSearch = true;
        init();
    }

    private void drawTextBox(GuiGraphics graphics, Component text) {
        int y = height / 2 - 32;
        graphics.fill(width / 2 - 115, y - 5, width / 2 + 115, y + 12, 0x50000000);
        graphics.drawCenteredString(font, text, width / 2, y, 0xFFFFFFFF);
    }

    private String getPlayerName() {
        return Minecraft.getInstance().player == null ? "Unknown" : Minecraft.getInstance().player.getGameProfile().getName();
    }

    private void search() {
        if (!shouldSearch) return;

        if (tab == Tab.LOCAL) {
            shouldSearch = false;

            // Fetch from local files
            DynamicAtlas.SCRATCH.clear();
            furniture = localFiles.stream()
                    .filter(l -> Utils.search(lastSearch, l.toString()))
                    .filter(l -> {
                        FurnitureData data = FurnitureDataManager.getData(l);
                        return tagFilter.equals("miscellaneous") || data == null || data.tag.equals(tagFilter);
                    })
                    .skip((long) page * ENTRIES_PER_PAGE)
                    .limit(ENTRIES_PER_PAGE)
                    .toList();
        } else {
            if (awaitingSearch || System.currentTimeMillis() < searchDebounceUntil) return;
            shouldSearch = false;

            // Fetch from the library
            awaitingSearch = true;
            Tab requestTab = tab;
            Map<String, String> params = new HashMap<>(Map.of(
                    "order", order.key(),
                    "descending", "true",
                    "offset", String.valueOf(page * ENTRIES_PER_PAGE),
                    "limit", String.valueOf(ENTRIES_PER_PAGE)
            ));
            if (tab == Tab.FAVORITES) params.put("liked_by", "me");
            if (tab == Tab.SUBMISSIONS) params.put("author_id", "me");
            if (similarTo != -1) {
                params.put("similar_to", String.valueOf(similarTo));
                params.put("order", "relevance");
            }

            // Search terms and the category as an exact tag filter
            List<String> terms = new LinkedList<>();
            if (!lastSearch.isBlank()) terms.add(lastSearch);
            if (!tagFilter.equals("miscellaneous")) terms.add("#" + tagFilter);
            if (!terms.isEmpty()) params.put("q", String.join(",", terms));

            CompletableFuture.runAsync(() -> {
                Response response = request(API.HttpMethod.GET, ContentListResponse.class, "v3/content/furniture", params);

                if (response instanceof ContentListResponse contentListResponse) {
                    Map<ResourceLocation, LiteContent> found = new LinkedHashMap<>();
                    for (LiteContent c : contentListResponse.contents()) {
                        found.put(ResourceLocation.fromNamespaceAndPath("library", c.content_id() + "." + c.version()), c);
                    }
                    List<ResourceLocation> foundFurniture = new LinkedList<>(found.keySet());
                    Minecraft.getInstance().execute(() -> {
                        if (tab == requestTab) {
                            libraryContents.putAll(found);
                            DynamicAtlas.SCRATCH.clear();
                            furniture = foundFurniture;
                            init();
                        }
                    });
                } else if (response instanceof ErrorResponse e && e.code() == 401) {
                    setError("gui.immersive_furniture.login_required");
                } else {
                    setError("gui.immersive_furniture.list_fetch_failed");
                }
                awaitingSearch = false;
            });
        }
    }

    private void publish(FurnitureData data) {
        if (uploading) return;
        uploading = true;

        CompletableFuture.runAsync(() -> {
            if (!Auth.hasToken()) return;

            // The library relies on baked textures
            FurnitureModelFactory.bakeMissingTextures(data);

            // Gather tags
            Set<String> tags = new LinkedHashSet<>(data.tags);
            if (data.hasCategory()) tags.add(data.tag);
            if (data.hasParticles()) tags.add("has_particles");
            if (data.hasSounds()) tags.add("has_sounds");
            if (data.canSit()) tags.add("can_sit");
            if (data.canSleep()) tags.add("can_sleep");
            if (data.hasDisplayItems()) tags.add("has_display_items");
            if (data.getUniqueSolidStates().size() > 1) tags.add("has_states");
            if (!data.dependencies.isEmpty()) tags.add("has_dependencies");
            if (!data.sources.isEmpty()) tags.add("has_modded_textures");
            if (data.inventorySize > 0) tags.add("has_inventory");
            if (data.lightLevel > 0) tags.add("is_light_source");
            tags.addAll(data.elements.stream()
                    .filter(e -> e.type == FurnitureData.ElementType.ELEMENT && e.material.source != null && !e.material.source.getPath().isEmpty())
                    .map(e -> e.material.source.getPath())
                    .distinct().toList());

            // Upload
            Response request = request(
                    data.contentid == -1 ? API.HttpMethod.POST : API.HttpMethod.PUT,
                    data.contentid == -1 ? ContentIdResponse.class : SuccessResponse.class,
                    data.contentid == -1 ? "v1/content/furniture" : "v1/content/furniture/" + data.contentid,
                    Map.of(

                    ), Map.of(
                            "title", data.name,
                            "meta", API.contentMeta(),
                            "data", new String(Base64.getEncoder().encode(Utils.toBytes(data.toTag()))),
                            "tags", tags
                    ));

            if (request instanceof ContentIdResponse response) {
                data.contentid = response.contentid();
                FurnitureDataManager.saveLocalFile(data);
                selected = null;
                Minecraft.getInstance().execute(() -> setTab(Tab.SUBMISSIONS));
            } else if (request instanceof SuccessResponse) {
                selected = null;
                init();
            } else if (request instanceof ErrorResponse response) {
                if (response.code() == 428) {
                    setError("gui.immersive_furniture.upload_duplicate");
                } else {
                    setError("gui.immersive_furniture.upload_failed");
                }
            }
        }).whenComplete((result, throwable) -> {
            if (throwable != null) {
                Common.logger.error("Failed to publish furniture", throwable);
                setError("gui.immersive_furniture.upload_failed");
            }
            uploading = false;
        });
    }
}
