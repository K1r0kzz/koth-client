package dev.koth.combatengine.client.gui.dashboard;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.config.AssignmentResult;
import dev.koth.combatengine.client.config.NameRegistry;
import dev.koth.combatengine.client.config.StoreMeta;
import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.render.HudRenderEvent;
import dev.koth.combatengine.client.gfx.ImageDecoder;
import dev.koth.combatengine.client.gfx.device.RenderDevice;
import dev.koth.combatengine.client.gfx.svg.SvgTextureCache;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.gui.DashboardScreen;
import dev.koth.combatengine.client.gui.HudEditorScreen;
import dev.koth.combatengine.client.gui.animations.AnimationRegistry;
import dev.koth.combatengine.client.gui.animations.SpringSpec;
import dev.koth.combatengine.client.gui.animations.TransitionSpec;
import dev.koth.combatengine.client.hud.ItemHudLayout;
import dev.koth.combatengine.client.keyboard.BindMode;
import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleManager;
import dev.koth.combatengine.client.modules.internals.Targets;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.render.ui.UiRenderer;
import dev.koth.combatengine.client.runtime.ScriptFiles;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.ColorSetting;
import dev.koth.combatengine.client.settings.CustomWidgetSetting;
import dev.koth.combatengine.client.settings.FloatRangeSetting;
import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.settings.HotbarSlotsSetting;
import dev.koth.combatengine.client.settings.IntSetting;
import dev.koth.combatengine.client.settings.KeybindSetting;
import dev.koth.combatengine.client.settings.MultiChoiceSetting;
import dev.koth.combatengine.client.settings.NamedRangeGroupSetting;
import dev.koth.combatengine.client.settings.RegistryListSetting;
import dev.koth.combatengine.client.settings.Setting;
import dev.koth.combatengine.client.settings.TextSetting;
import dev.koth.combatengine.client.settings.list.RegistryEntryGroup;
import dev.koth.combatengine.client.settings.list.SelectionState;
import dev.koth.combatengine.client.settings.range.NamedRange;
import dev.koth.combatengine.client.settings.range.RangeBand;
import dev.koth.combatengine.client.settings.range.RangeBounds;
import dev.koth.combatengine.client.ui.ImmediateUiContext;
import dev.koth.combatengine.client.ui.InputState;
import dev.koth.combatengine.client.ui.Interaction;
import dev.koth.combatengine.client.ui.KeyStroke;
import dev.koth.combatengine.client.ui.LayoutMath;
import dev.koth.combatengine.client.ui.LayoutMetrics;
import dev.koth.combatengine.client.ui.UiId;
import dev.koth.combatengine.client.ui.UiRect;
import dev.koth.combatengine.client.utils.strings.Concat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;

public final class DashboardController {
   private static final String SIDEBAR_MODULE_INDICATOR = "sidebar/Module-indicator";
   private static final String MODULE_SEARCH_ID = "Module/search";
   private static final String SEARCH_SHOWN_PROPERTY = "shown";
   private static final String MODULES_LABEL = "Modules";
   private static final String OVERLAYS_LABEL = "Overlays";
   private static final String OVERLAYS_DESCRIPTION = "Choose which overlays appear in-game. Right-click one to open its settings.";
   private static final String OVERLAY_ID_PREFIX = "overlays/";
   private static final String HOVER_PROPERTY = "hover";
   private static final String TOGGLE_ID_SUFFIX = "/toggle";
   private static final String MODULE_SEARCH_FIELD_ID = "Module/search";
   private static final String FOCUS_PROPERTY = "focus";
   private static final String MODULE_SEARCH_PLACEHOLDER = "Search modules";
   private static final String SINGLE_RESULT = " result";
   private static final String MULTIPLE_RESULTS = " results";
   private static final String TOGGLE_POSITION_PROPERTY = "position";
   private static final String TOGGLE_VELOCITY_PROPERTY = "position";
   private static final String SIDEBAR_CATEGORY_PREFIX = "sidebar/ModuleCategory/";
   private static final String CATEGORY_OPEN_PROPERTY = "open";
   private static final String CATEGORIES_LABEL = "CATEGORIES";
   private static final String SIDEBAR_MODULE_PREFIX = "sidebar/Module/";
   private static final String ENABLED_PROPERTY = "enabled";
   private static final String CATEGORY_TINT_ID = "sidebar/ModuleCategory";
   private static final String CATEGORY_TINT_PROPERTY = "tint";
   private static final String SIDEBAR_APP_PREFIX = "sidebar/app/";
   private static final String APP_TINT_PROPERTY = "tint";
   private static final String CONFIGS_NAV_LABEL = "Configs";
   private static final String FRIENDS_NAV_LABEL = "Friends";
   private static final String OVERLAYS_NAV_LABEL = "Overlays";
   private static final String MODIFY_HUD_NAV_LABEL = "Modify HUD";
   private static final String FRIENDS_TITLE = "Friends";
   private static final String FRIENDS_DESCRIPTION = "Players KOTH will never target";
   private static final String FRIEND_SEARCH_PLACEHOLDER = "Search friends...";
   private static final String FRIEND_COUNT_SUFFIX = " friends";
   private static final String FRIEND_ADD_ID = "friends/add";
   private static final String FRIEND_ADD_FOCUS_PROPERTY = "focus";
   private static final String FRIEND_NAME_PLACEHOLDER = "Add a player by name...";
   private static final String ADD_LABEL = "Add";
   private static final String NO_FRIENDS_LABEL = "No friends yet — add one above.";
   private static final String NO_FRIEND_MATCHES_LABEL = "No friends match that search.";
   private static final String FRIEND_CARD_PREFIX = "cards/friend/";
   private static final String FRIEND_LABEL = "Friend";
   private static final String REMOVE_LABEL = "Remove";
   private static final String CARD_HOVER_PROPERTY = "hover";
   private static final String CONFIGS_TITLE = "Configs";
   private static final String FRIEND_SEARCH_ID = "friends/search";
   private static final String CONFIG_SEARCH_ID = "configs/search";
   private static final String SCRIPT_SEARCH_ID = "scripts/search";
   private static final String RESET_FILTER_LABEL = "Reset";
   private static final String FILTER_LABEL = "Filter";
   private static final String UPLOAD_LABEL = "Upload";
   private static final String SCRIPTS_TITLE = "Scripts";
   private static final String SCRIPTS_DESCRIPTION = "Browse, enable and manage your scripts";
   private static final String SCRIPT_SEARCH_PLACEHOLDER = "Search scripts...";
   private static final String SCRIPT_SEGMENT_ID = "scripts/segment";
   private static final String PUBLIC_SEGMENT_LABEL = "Public";
   private static final String PRIVATE_SEGMENT_LABEL = "Private";
   private static final String SCRIPT_COUNT_SUFFIX = " scripts";
   private static final String NEW_SCRIPT_LABEL = "New Script";
   private static final String SCRIPT_CARD_PREFIX = "cards/script/";
   private static final String SCRIPT_PUBLIC_LABEL = "Public";
   private static final String SCRIPT_PRIVATE_LABEL = "Private";
   private static final String BY_AUTHOR_PREFIX = "by ";
   private static final String SCRIPT_ID_PREFIX = "scripts/";
   private static final String SCRIPT_TOGGLE_SUFFIX = "/toggle";
   private static final String SCRIPT_ENABLED_LABEL = "Enabled";
   private static final String SCRIPT_DISABLED_LABEL = "Disabled";
   private static final String EDIT_SCRIPT_LABEL = "Edit";
   private static final String SEGMENT_SELECTION_PROPERTY = "selection";
   private static final String CONFIGS_DESCRIPTION = "Browse, search and manage your configurations";
   private static final String CONFIG_SEARCH_PLACEHOLDER = "Search configs...";
   private static final String CONFIG_SEGMENT_ID = "configs/segment";
   private static final String YOUR_CONFIGS_LABEL = "Your configs";
   private static final String BROWSE_CONFIGS_LABEL = "Browse";
   private static final String CONFIG_COUNT_SUFFIX = " configs";
   private static final String COPIES_OF_PREFIX = "Copies of ";
   private static final String NEW_CONFIG_LABEL = "New Config";
   private static final String SINGLEPLAYER_ID = "singleplayer";
   private static final String SINGLEPLAYER_LABEL = "Singleplayer";
   private static final String REFRESH_CONFIGS_ERROR = "Failed to refresh cloud configs UI";
   private static final String CONFIG_ICON_ERROR = "Failed to decode config server icon for profile '{}': {}";
   private static final String MONTHS_AGO_SUFFIX = "mo ago";
   private static final String WEEKS_AGO_SUFFIX = "w ago";
   private static final String DAYS_AGO_SUFFIX = "d ago";
   private static final String HOURS_AGO_SUFFIX = "h ago";
   private static final String MINUTES_AGO_SUFFIX = "m ago";
   private static final String CONFIG_CARD_PREFIX = "cards/config/";
   private static final String ACTIVE_CONFIG_LABEL = "Active";
   private static final String OWN_CONFIG_LABEL = "Yours";
   private static final String CONFIG_COPIES_SUFFIX = " copies";
   private static final String ADDED_CONFIG_LABEL = "Added";
   private static final String CONFIG_AUTHOR_PREFIX = "by ";
   private static final String CONFIG_SOURCE_AUTHOR_PREFIX = "from ";
   private static final String UNPUBLISHED_CHANGES_LABEL = "Unpublished changes";
   private static final String UPDATE_AVAILABLE_LABEL = "Update available";
   private static final String CONFIG_MENU_ACTION_SEPARATOR = "/menu/";
   private static final String SETTING_ID_SEGMENT = "setting";
   private static final String CHOICE_OPTION_ID_SEGMENT = "option";
   private static final String DEFAULT_SETTING_SECTION = "Settings";
   private static final String CONTINUED_SECTION_SUFFIX = " ·";
   private static final String EMPTY_SETTINGS_TITLE = "Settings";
   private static final String EMPTY_SETTINGS_DESCRIPTION = "This Module has no settings.";
   private static final float[] SETTING_COLUMN_X = new float[]{330.0F, 860.0F, 1390.0F};
   private static final String MAIN_SETTINGS_LABEL = "Main";
   private static final String TOGGLE_FEATURE_LABEL = "Toggle";
   private static final String VISIBLE_FEATURE_LABEL = "Visible";
   private static final String FEATURE_VISIBLE_SUFFIX = "/visible";
   private static final String BIND_LABEL = "Bind";
   private static final String BIND_ID_PREFIX = "bind/";
   private static final String BIND_MODE_ID_PREFIX = "bind/";
   private static final String BIND_MODE_SUFFIX = "/mode";
   private static final String BIND_WIDTH_PROPERTY = "width";
   private static final String PRESS_KEY_LABEL = "Press a key...";
   private static final String SIDEBAR_CATEGORY_INPUT_ID = "sidebar/ModuleCategory";
   private static final String SIDEBAR_MODULE_INPUT_PREFIX = "sidebar/Module/";
   private static final String SIDEBAR_CONFIGS_INPUT_ID = "sidebar/configs";
   private static final String SIDEBAR_FRIENDS_INPUT_ID = "sidebar/friends";
   private static final String SIDEBAR_OVERLAYS_INPUT_ID = "sidebar/overlays";
   private static final String SIDEBAR_HUD_EDITOR_INPUT_ID = "sidebar/hud-editor";
   private static final String AUTOSAVE_CONFIG_ID = "_autosave";
   private static final String FRIEND_SEARCH_INPUT_ID = "friends/search";
   private static final String FRIEND_NAME_INPUT_ID = "friends/name";
   private static final String FRIEND_ADD_INPUT_ID = "friends/add";
   private static final String FRIEND_INPUT_PREFIX = "friends/";
   private static final String FRIEND_REMOVE_SUFFIX = "/remove";
   private static final String NEW_EDITOR_SCRIPT_LABEL = "New Script";
   private static final String DEFAULT_EDITOR_LANGUAGE = "Lua";
   private static final String EDITOR_IMPORT_LABEL = "Import";
   private static final String EDITOR_SAVE_LABEL = "Save";
   private static final String EDITOR_COMPILE_LABEL = "Compile";
   private static final String EDITOR_SCROLL_ID = "editor/scroll";
   private static final String EDITOR_SCROLL_PROPERTY = "line";
   private static final String EDITOR_ACTIVE_LINE_ID = "editor/active-line";
   private static final String EDITOR_ACTIVE_LINE_PROPERTY = "wash";
   private static final String EDITOR_OUTPUT_LABEL = "Output";
   private static final String EDITOR_SAVED_LABEL = "Saved";
   private static final String EDITOR_ENCODING_LINE_PREFIX = " · UTF-8 · Ln ";
   private static final String EDITOR_COLUMN_PREFIX = ", Col ";
   private static final String EDITOR_STATUS_SEPARATOR = " · ";
   private static final String EDITOR_OUTPUT_PREFIX = "> ";
   private static final String EDITOR_MODIFIED_LABEL = "Modified";
   private static final String SYNTAX_COMMENT_PREFIX = "--";
   private static final String PULSE_COMMENT_PREFIX = "--";
   private static final Set<String> EDITOR_KEYWORDS = Set.of("local", "function", "if", "then", "end", "return", "and", "or", "not");
   private static final String MODAL_NEW_TITLE = "New Config";
   private static final String MODAL_EDIT_TITLE = "Edit Config";
   private static final String MODAL_COPY_TITLE = "Add Another Copy";
   private static final String MODAL_PUBLISH_TITLE = "Publish Config";
   private static final String MODAL_UPDATE_TITLE = "Update Public Config";
   private static final String MODAL_NEW_DESCRIPTION = "Save your current settings as a new configuration";
   private static final String MODAL_EDIT_ACTIVE_DESCRIPTION = "Saves these details and your current settings";
   private static final String MODAL_EDIT_DESCRIPTION = "Rename or describe this configuration";
   private static final String MODAL_COPY_DESCRIPTION = "Keeps your current copy and adds a fresh one, then loads it";
   private static final String MODAL_PUBLISH_DESCRIPTION = "Share a snapshot. Later changes stay private until you update it";
   private static final String MODAL_UPDATE_DESCRIPTION = "Replace the public version with this config's current settings";
   private static final String MODAL_PUBLIC_NAME_LABEL = "Public name";
   private static final String MODAL_NAME_LABEL = "Name";
   private static final String MODAL_NAME_ID = "modal/name";
   private static final String MODAL_NAME_PLACEHOLDER = "e.g. rage pvp";
   private static final String MODAL_TYPE_LABEL = "Type";
   private static final String MODAL_GHOST_LABEL = "Ghost";
   private static final String MODAL_RAGE_LABEL = "Rage";
   private static final String MODAL_DESCRIPTION_LABEL = "Description (optional)";
   private static final String MODAL_DESCRIPTION_ID = "modal/description";
   private static final String MODAL_DESCRIPTION_PLACEHOLDER = "What is this config for?";
   private static final String MODAL_FRIENDS_NOTICE = "Your friends list isn't shared";
   private static final String MODAL_CANCEL_LABEL = "Cancel";
   private static final String MODAL_CREATE_LABEL = "Create";
   private static final String MODAL_SAVE_LABEL = "Save";
   private static final String MODAL_ADD_LABEL = "Add";
   private static final String MODAL_PUBLISH_LABEL = "Publish";
   private static final String MODAL_UPDATE_LABEL = "Update";
   private static final String TYPE_CHOICE_ID_PREFIX = "choice/";
   private static final String CONFIG_MENU_INPUT_PREFIX = "configs/menu/";
   private static final String CONFIG_MENU_INPUT_SEPARATOR = "/menu/";
   private static final String MODAL_CLOSE_INPUT_ID = "modal/close";
   private static final String MODAL_CANCEL_INPUT_ID = "modal/cancel";
   private static final String MODAL_COMMIT_INPUT_ID = "modal/commit";
   private static final String MODAL_NAME_INPUT_ID = "modal/name";
   private static final String MODAL_GHOST_INPUT_ID = "modal/type/ghost";
   private static final String MODAL_RAGE_INPUT_ID = "modal/type/rage";
   private static final String MODAL_DESCRIPTION_INPUT_ID = "modal/description";
   private static final String RAGE_TYPE_ID = "RAGE";
   private static final String COPY_NUMBER_PREFIX = " (";
   private static final String UNTITLED_CONFIG_NAME = "untitled config";
   private static final String MODAL_GHOST_TYPE_ID = "GHOST";
   private static final String MODAL_RAGE_TYPE_ID = "RAGE";
   private static final String CONFIG_SAVED_STATUS = "Saved";
   private static final String CONFIGS_YOURS_INPUT_ID = "configs/yours";
   private static final String CONFIGS_BROWSE_INPUT_ID = "configs/browse";
   private static final String CONFIG_SEARCH_INPUT_ID = "configs/search";
   private static final String CONFIG_SOURCE_FILTER_INPUT_ID = "configs/source-filter";
   private static final String CONFIG_MORE_INPUT_PREFIX = "configs/";
   private static final String CONFIG_MORE_SUFFIX = "/more";
   private static final String CONFIG_ACTION_INPUT_PREFIX = "configs/";
   private static final String CONFIG_PRIMARY_SUFFIX = "/primary";
   private static final String CONFIG_SECONDARY_SUFFIX = "/secondary";
   private static final String NEW_CONFIG_INPUT_ID = "configs/new";
   private static final String FEATURE_BIND_INPUT_SUFFIX = "/bind";
   private static final String FEATURE_TOGGLE_MODE_INPUT_SUFFIX = "/bind-mode/toggle";
   private static final String FEATURE_HOLD_MODE_INPUT_SUFFIX = "/bind-mode/hold";
   private static final String FEATURE_VISIBLE_INPUT_SUFFIX = "/visible";
   private static final String SLIDER_VISUAL_VALUE = "visual-value";
   private static final String SLIDER_VISUAL_MINIMUM = "visual-min";
   private static final String SLIDER_VISUAL_MAXIMUM = "visual-max";
   private static final String RANGE_VALUE_SEPARATOR = " - ";
   private static final String SETTING_FLOAT_FORMAT = "%.2f";
   private static final String NONEDITABLE_SETTING_LABEL = "Not editable here";
   private static final String CHOICE_CHEVRON_ID = "chevron";
   private static final String CHOICE_CHEVRON_PROPERTY = "up";
   private static final String SETTING_PRESS_KEY_LABEL = "Press a key...";
   private static final String MULTI_SEARCH_ID_SEGMENT = "search";
   private static final String MULTI_SEARCH_PLACEHOLDER = "Search options";
   private static final String NO_MULTI_MATCHES_LABEL = "No options match that search.";
   private static final String OPTION_FILL_PROPERTY = "fill";
   private static final String OPTION_INDICATOR_PROPERTY = "indicator";
   private static final String PREVIEW_PREVIOUS_ID = "prev";
   private static final String PREVIEW_NEXT_ID = "next";
   private static final String EDIT_SETTING_LABEL = "Edit";
   private static final String ANY_REGISTRY_ENTRY_LABEL = "Any";
   private static final String SELECTED_REGISTRY_ENTRIES_SUFFIX = " selected";
   private static final String COLOR_PICKER_TITLE = "Color";
   private static final String COLOR_HEX_FORMAT = "#%02X%02X%02X";
   private static final String COLOR_PRESETS_LABEL = "PRESETS";
   private static final String COLOR_TARGET_ID_SEGMENT = "color-target";
   private static final String COLOR_TARGET_SELECTION = "selection";
   private static final int[] COLOR_PRESETS = new int[]{-16731500, -12024197, -2535139, -1, -15658735, -18176, -2615010, -7453523, -12234340};
   private static final String REGISTRY_SEARCH_ID = "picker/search";
   private static final String REGISTRY_SEARCH_PLACEHOLDER = "Search entries";
   private static final String REGISTRY_GROUPS_LABEL = "GROUPS";
   private static final String REGISTRY_NO_MATCHES_LABEL = "No entries match that search.";
   private static final String REGISTRY_ANY_ALLOWED_LABEL = "Any entry allowed";
   private static final String REGISTRY_SELECTION_SUFFIX = " selected";
   private static final String REGISTRY_CLEAR_LABEL = "Clear";
   private static final String REGISTRY_ENTRY_ID_PREFIX = "picker/entry/";
   private static final String RANGE_DRAG_OFFSET_PROPERTY = "offset";
   private static final String RANGE_OFFSET_PROPERTY = "offset";
   private static final String RANGE_EDITOR_ID = "editor";
   private static final String RANGE_EDITOR_OPEN_PROPERTY = "open";
   private static final String RANGE_CHIP_ID = "chip";
   private static final String RANGE_CHIP_LIT_PROPERTY = "lit";
   private static final String RANGE_TOGGLE_ID = "toggle";
   private static final String NAMED_RANGE_SLIDER_ID = "range";
   private static final String ANY_RANGE_LABEL = "Any";
   private static final String UNDER_RANGE_PREFIX = "Under ";
   private static final String NAMED_RANGE_FLOAT_FORMAT = "%.1f";
   private static final String SCRIPT_PUBLIC_INPUT_ID = "scripts/public";
   private static final String SCRIPT_PRIVATE_INPUT_ID = "scripts/private";
   private static final String SCRIPT_SEARCH_INPUT_ID = "scripts/search";
   private static final String SCRIPT_FILTER_INPUT_ID = "scripts/filter";
   private static final String SCRIPT_UPLOAD_INPUT_ID = "scripts/upload";
   private static final String SCRIPT_INPUT_PREFIX = "scripts/";
   private static final String SCRIPT_EDIT_SUFFIX = "/edit";
   private static final String NEW_SCRIPT_INPUT_ID = "scripts/new";
   private static final String EDITOR_BACK_INPUT_ID = "editor/back";
   private static final String EDITOR_IMPORT_INPUT_ID = "editor/import";
   private static final String EDITOR_SAVE_INPUT_ID = "editor/save";
   private static final String EDITOR_COMPILE_INPUT_ID = "editor/compile";
   private static final String EDITOR_CODE_INPUT_ID = "editor/code";
   private static final String EDITOR_SCROLLBAR_INPUT_ID = "editor/scrollbar";
   private static final String EDITOR_TAB_TEXT = "    ";
   private static final String CLIPBOARD_WINDOWS_NEWLINE = "\r\n";
   private static final String SCRIPT_NOT_LOADED_MESSAGE = "not loaded — run to compile";
   private static final String SCRIPT_LOADED_PREFIX = "loaded as ";
   private static final String NEW_SCRIPT_MESSAGE = "new script — save to create the file";
   private static final String SCRIPT_WRITE_FAILURE_PREFIX = "could not write ";
   private static final String SCRIPT_SAVED_PREFIX = "saved ";
   private static final String LOCAL_SCRIPT_AUTHOR = "Local";
   private static final String LOCAL_SCRIPT_LANGUAGE = "JS";
   private static final String UNTITLED_SCRIPT_FILENAME = "untitled.js";
   private static final String UNTITLED_SCRIPT_PREFIX = "untitled-";
   private static final String SCRIPT_FILE_EXTENSION = ".js";
   private static final String NUMERIC_VALUE_INPUT_ID = "value";
   private static final String RANGE_MAX_INPUT_ID = "max";
   private static final String RANGE_MIN_INPUT_ID = "min";
   private static final String MULTI_SEARCH_INPUT_ID = "search";
   private static final String MULTI_OPTION_INPUT_ID = "option";
   private static final String PREVIEW_PREVIOUS_INPUT_ID = "prev";
   private static final String PREVIEW_NEXT_INPUT_ID = "next";
   private static final String COLOR_TARGET_INPUT_PREFIX = "color/target/";
   private static final String COLOR_SQUARE_INPUT_ID = "color/sb";
   private static final String COLOR_HUE_INPUT_ID = "color/hue";
   private static final String COLOR_ALPHA_INPUT_ID = "color/alpha";
   private static final String COLOR_PRESET_INPUT_PREFIX = "color/preset/";
   private static final String REGISTRY_SEARCH_INPUT_ID = "picker/search";
   private static final String REGISTRY_GROUP_INPUT_PREFIX = "picker/group/";
   private static final String REGISTRY_ENTRY_INPUT_PREFIX = "picker/entry/";
   private static final String REGISTRY_CLEAR_INPUT_ID = "picker/clear";
   private static final String NAMED_TOGGLE_INPUT_ID = "toggle";
   private static final String NAMED_CHIP_INPUT_ID = "chip";
   private static final String NAMED_UP_INPUT_ID = "up";
   private static final String NAMED_DOWN_INPUT_ID = "down";
   private static final String NAMED_SLIDER_INPUT_ID = "range";
   private static final String NAMED_PRESET_INPUT_ID = "preset";
   private static final String NAMED_MAX_INPUT_ID = "max";
   private static final String NAMED_MIN_INPUT_ID = "min";
   private static final String CONDITION_ID_PREFIX = "condition/";
   private static final String CONDITION_FILL_PROPERTY = "fill";
   private static final String CONDITION_INDICATOR_PROPERTY = "indicator";
   private static final String DEFAULT_SCRIPT = new String(
      "const script = {\n    name: \"New Script\", description: \"\", ModuleCategory: \"UTILITY\", key: -1,\n\n    events: {\n        enable: function () {\n            Console.log(\"enabled\");\n        }, disable: function () {\n        }, tick: function () {\n        }\n    }\n};\n"
   );
   public static final DashboardController INSTANCE = new DashboardController();
   private RenderDevice renderDevice;
   private SvgTextureCache svgTextures;
   private LayoutMetrics canvas;
   private final ImmediateUiContext ui;
   private final AnimationRegistry animations;
   private DashboardPage page = DashboardPage.Module;
   private Module selectedFeature;
   private ModuleCategory expandedCategory;
   private Module selectedOverlay;
   private int keyboardNavigationIndex;
   private String moduleSearch;
   private String friendSearch;
   private String friendName;
   private String configSearch;
   private String scriptSearch;
   private boolean enabledScriptsOnly;
   private boolean publicScripts;
   private boolean browsePublicConfigs;
   private String copiesSourceId;
   private String copiesSourceName;
   private float copiesFilterWidth;
   private float configScroll;
   private final List<ScriptCard> scriptCards;
   private final List<SettingRow> settingRows;
   private final List<SettingSectionLayout> settingSections;
   private final Map<UiId, String> multiChoiceSearches;
   private NamedRange editedNamedRange;
   private NamedRange draggedNamedRange;
   private NamedRange numericNamedRange;
   private float namedRangeDragOffset;
   private FloatRangeSetting draggedFloatRange;
   private boolean draggingUpperRange;
   private boolean draggingUpperNamedRange;
   private boolean capturingBind;
   private Module bindingFeature;
   private KeybindSetting bindingSetting;
   private boolean suppressCharacters;
   private boolean selectingEditorText;
   private ColorSetting openColorPicker;
   private RegistryListSetting<?> openRegistryPicker;
   private String registrySearch;
   private String registryCacheKey;
   private float registryScroll;
   private final List<RegistryPickerRow> registryRows;
   private final List<SelectionState> registryGroupStates;
   private Setting numericSetting;
   private boolean editingUpperRange;
   private String numericText;
   private TextSetting textSetting;
   private String settingText;
   private MultiChoiceSetting searchedMultiChoice;
   private final Map<UiId, Float> multiChoiceScroll;
   private final Map<Module, Float> featureBindWidths;
   private final List<FeatureRow> sidebarRows;
   private final Map<ModuleCategory, Float> categoryOpenness;
   private final Map<ModuleCategory, Float> categoryHeadingY;
   private float sidebarScroll;
   private float sidebarContentHeight;
   private float sidebarFooterY;
   private final List<ConfigCard> configCards = new ArrayList<>();
   private final Map<String, TextureView> serverIcons;
   private String activeConfigId;
   private final ScriptEditorState editor;
   private int selectedScriptIndex;
   private final List<String> editorOutput;
   private TextureView backdrop;
   private long openedAtNanos;
   private long pageChangedAtNanos;
   private long closingAtNanos;
   private long previousFrameNanos;
   private long editorPulseStartedNanos;
   private float deltaSeconds;
   private boolean closing;
   private float viewportScale;
   private float viewportLeft;
   private float viewportTop;
   private float zoom;
   private float openingOpacity;
   private float layerOpacity;
   private float animationScale;
   private float pivotX;
   private float pivotY;
   private float localOffsetX;
   private float localOffsetY;
   private float verticalOffset;
   private float iconRasterScale;
   private float sidebarIndicatorY;
   private int pageTransitionDirection;
   private float mouseX;
   private float mouseY;
   private boolean modalOpen;
   private ConfigCard modalCard;
   private ChoiceSetting openChoice;
   private UiRect choiceAnchor;
   private float minimumChoiceWidth;
   private float choiceScroll;
   private long choiceOpenedAtNanos;
   private ConfigModalMode modalMode;
   private long modalOpenedAtNanos;
   private String modalName;
   private String modalDescription;
   private boolean modalGhost;
   private TextInputFocus textFocus;
   private String contextMenuCardId;
   private UiRect contextMenuAnchor;
   private long contextMenuOpenedAtNanos;
   private String pendingConfirmationId;
   private long confirmationStartedAtMillis;
   private String statusConfigId;
   private String statusMessage = "";
   private long statusStartedAtMillis;

   private DashboardController() {
      this.contextMenuAnchor = new UiRect(0.0F, 0.0F, 0.0F, 0.0F);
      this.modalMode = ConfigModalMode.NEW;
      this.scriptCards = new ArrayList<>();
      this.ui = new ImmediateUiContext();
      this.animations = new AnimationRegistry();
      this.editorOutput = new ArrayList<>();
      this.categoryOpenness = new HashMap<>();
      this.categoryHeadingY = new HashMap<>();
      this.featureBindWidths = new HashMap<>();
      this.settingRows = new ArrayList<>();
      this.settingSections = new ArrayList<>();
      this.registrySearch = "";
      this.choiceAnchor = new UiRect(0.0F, 0.0F, 0.0F, 0.0F);
      this.minimumChoiceWidth = 96.0F;
      this.settingText = "";
      this.numericText = "";
      this.modalGhost = true;
      this.copiesSourceName = "";
      this.textFocus = TextInputFocus.NONE;
      this.selectedScriptIndex = -1;
      this.modalName = "";
      this.modalDescription = "";
      this.configSearch = "";
      this.scriptSearch = "";
      this.friendSearch = "";
      this.moduleSearch = "";
      this.friendName = "";
      this.editor = new ScriptEditorState(DEFAULT_SCRIPT);
      this.canvas = LayoutMetrics.fit(1920.0F, 1080.0F, 1920.0F, 1080.0F);
      this.iconRasterScale = -1.0F;
      this.zoom = 1.0F;
      this.openingOpacity = 1.0F;
      this.animationScale = 1.0F;
      this.layerOpacity = 1.0F;
      this.mouseX = -1.0F;
      this.mouseY = -1.0F;
      this.sidebarIndicatorY = 212.0F;
      this.sidebarFooterY = 790.0F;
      this.previousFrameNanos = System.nanoTime();
      this.openedAtNanos = System.nanoTime();
      this.pageChangedAtNanos = System.nanoTime();
      this.sidebarRows = new ArrayList<>();
      this.activeConfigId = "";
      this.serverIcons = new HashMap<>();
      this.pageTransitionDirection = 1;
      this.multiChoiceScroll = new HashMap<>();
      this.multiChoiceSearches = new HashMap<>();
      this.registryRows = new ArrayList<>();
      this.registryGroupStates = new ArrayList<>();
      this.registryCacheKey = "";
      this.animations.setDurationScale(readMotionMultiplier());
   }

   public void initialize(RenderDevice device) {
      if (this.svgTextures != null && this.renderDevice != device) {
         this.svgTextures.close();
         this.svgTextures = null;
      }

      this.renderDevice = device;
      if (this.svgTextures == null) {
         this.svgTextures = new SvgTextureCache(device, KothCombatClient.LOGGER);
      }

      float scale = Math.min(guiWidth() / 1920.0F, guiHeight() / 1080.0F);
      this.iconRasterScale = Math.max(0.01F, (float)(scale * 2.0));
      this.preloadDashboardIcons(this.iconRasterScale);
   }

   public void onScreenOpened() {
      this.requestRefresh();
      this.refreshData();
      this.openedAtNanos = System.nanoTime();
      this.previousFrameNanos = this.openedAtNanos;
      this.closing = false;
      this.closingAtNanos = 0L;
      this.editorPulseStartedNanos = 0L;
      this.ui.setEnabled(false);
   }

   private void refreshData() {
      List<ModuleCategory> categories = NameRegistry.categories();
      if (!categories.isEmpty()) {
         if (this.expandedCategory != null && !categories.contains(this.expandedCategory)) {
            this.expandedCategory = categories.getFirst();
         }

         if (this.selectedFeature == null) {
            if (this.expandedCategory != null) {
               List<Module> features = NameRegistry.features(this.expandedCategory, false);
               this.selectedFeature = features.isEmpty() ? null : features.getFirst();
            }

            if (this.selectedFeature == null) {
               this.selectedFeature = this.findInitialFeature(categories);
            }

            if (this.page == DashboardPage.Module) {
               this.keyboardNavigationIndex = this.selectedFeatureIndex();
            }
         }
      }
   }

   private Module findInitialFeature(List<ModuleCategory> categories) {
      Module targets = ModuleManager.find(Targets.class).orElse(null);
      if (targets != null && targets.isVisible()) {
         return targets;
      } else {
         for (ModuleCategory moduleCategory : categories) {
            List<Module> features = NameRegistry.features(moduleCategory, false);
            if (!features.isEmpty()) {
               return features.getFirst();
            }
         }

         return null;
      }
   }

   private int selectedFeatureIndex() {
      int index = 0;

      for (ModuleCategory moduleCategory : NameRegistry.categories()) {
         for (Module Module : NameRegistry.features(moduleCategory, false)) {
            if (Module == this.selectedFeature) {
               return index;
            }

            index++;
         }
      }

      return index;
   }

   private void requestRefresh() {
      if (KothCombatClient.ModuleConfig != null) {
         KothCombatClient.ModuleConfig.listAsync().thenAcceptAsync(this::acceptConfigMetadata, MinecraftClient.getInstance());
      }
   }

   private void acceptConfigMetadata(List<StoreMeta> profiles) {
      try {
         this.configCards.clear();

         for (StoreMeta metadata : profiles) {
            if (metadata != null && !metadata.name().startsWith("_")) {
               String server = metadata.serverName();
               String serverLabel = server != null && !server.isBlank() && !server.equals("singleplayer") ? server : "Singleplayer";
               if (metadata.active()) {
                  this.activeConfigId = metadata.id();
               }

               this.configCards
                  .add(
                     new ConfigCard(
                        metadata,
                        serverLabel,
                        this.serverIcon(metadata),
                        this.formatUpdatedTime(metadata.updatedAt()),
                        metadata.id().equals(this.activeConfigId) || metadata.active()
                     )
                  );
            }
         }

         for (ConfigCard card : this.configCards) {
            ConfigCard source = card.sourceId.isBlank() ? null : this.findConfig(card.sourceId);
            if (source != null && source.publicVisibility && !source.owned) {
               card.sourceAuthor = source.author;
            }
         }

         if (!configsAvailable()) {
            this.browsePublicConfigs = false;
         }
      } catch (Exception var6) {
         KothCombatClient.LOGGER.error("Failed to refresh cloud configs UI", var6);
      }
   }

   private ConfigCard findConfig(String id) {
      if (id != null && !id.isBlank()) {
         for (ConfigCard card : this.configCards) {
            if (card.id.equals(id)) {
               return card;
            }
         }

         return null;
      } else {
         return null;
      }
   }

   private TextureView serverIcon(StoreMeta metadata) {
      if (metadata.serverIcon() != null && KothCombatClient.renderDevice != null) {
         try {
            return this.serverIcons.computeIfAbsent(metadata.id(), ignored -> ImageDecoder.decodeTexture(KothCombatClient.renderDevice, metadata.serverIcon()));
         } catch (Exception var3) {
            KothCombatClient.LOGGER.warn("Failed to decode config server icon for profile '{}': {}", metadata.name(), var3.getMessage());
            return null;
         }
      } else {
         return null;
      }
   }

   private String formatUpdatedTime(long updatedAtMillis) {
      if (updatedAtMillis <= 0L) {
         return "";
      } else {
         long minutes = (System.currentTimeMillis() - updatedAtMillis) / 60000L;
         if (minutes >= 43200L) {
            return minutes / 43200L + "mo ago";
         } else if (minutes >= 10080L) {
            return minutes / 10080L + "w ago";
         } else if (minutes >= 1440L) {
            return minutes / 1440L + "d ago";
         } else {
            return minutes >= 60L ? minutes / 60L + "h ago" : Math.max(1L, minutes) + "m ago";
         }
      }
   }

   private void preloadDashboardIcons(float scale) {
      this.preloadIcon(scale, DashboardIcon.SIDEBAR_GLOW, 270.0F, 80.0F);
      this.preloadIcon(scale, DashboardIcon.LOGO, 44.0F, 44.0F);

      for (DashboardIcon icon : new DashboardIcon[]{
         DashboardIcon.COMBAT,
         DashboardIcon.VISUALS,
         DashboardIcon.UTILITY,
         DashboardIcon.WORLD,
         DashboardIcon.PLANET,
         DashboardIcon.MANAGER,
         DashboardIcon.LEGIT,
         DashboardIcon.FILTER,
         DashboardIcon.EDITOR_IMPORT
      }) {
         this.preloadIcon(scale, icon, 16.0F, 16.0F);
      }

      for (DashboardIcon icon : new DashboardIcon[]{
         DashboardIcon.CONFIGS,
         DashboardIcon.SCRIPTS,
         DashboardIcon.FRIENDS,
         DashboardIcon.PROFILE,
         DashboardIcon.OVERLAYS,
         DashboardIcon.MODIFY_HUD,
         DashboardIcon.DELETE,
         DashboardIcon.MORE
      }) {
         this.preloadIcon(scale, icon, 20.0F, 20.0F);
      }

      for (DashboardIcon icon : new DashboardIcon[]{
         DashboardIcon.CHEVRON, DashboardIcon.GHOST, DashboardIcon.DANGER, DashboardIcon.SCRIPT_CARD, DashboardIcon.EDITOR_RUN
      }) {
         this.preloadIcon(scale, icon, 14.0F, 14.0F);
      }

      for (DashboardIcon icon : new DashboardIcon[]{DashboardIcon.PUBLIC, DashboardIcon.PRIVATE}) {
         this.preloadIcon(scale, icon, 12.0F, 12.0F);
      }

      this.preloadIcon(scale, DashboardIcon.PLUS, 24.0F, 24.0F);
      this.preloadIcon(scale, DashboardIcon.EDITOR_SCRIPT, 18.0F, 18.0F);
      this.preloadIcon(scale, DashboardIcon.BIND_TOGGLE, 11.25F, 11.25F);
      this.preloadIcon(scale, DashboardIcon.BIND_HOLD, 11.162F, 15.5625F);
   }

   @Subscribe
   public void onHudRender(HudRenderEvent event) {
      if (MinecraftRenderState.getScreen() instanceof DashboardScreen) {
         UiRenderer renderer = event.getRenderer();
         this.refreshData();
         this.updateCanvas();
         this.updateFrameClock();
         float width = guiWidth();
         float height = guiHeight();
         this.ui.beginFrame(width, height, 1920.0F, 1080.0F);
         this.animations.beginFrame(System.nanoTime() / 1.0E9, this.deltaSeconds);
         this.layoutSidebarRows();
         this.sidebarIndicatorY = this.animations
            .spring(UiId.ROOT.child("sidebar/Module-indicator"), "y", this.sidebarIndicatorY, this.selectedSidebarIndicatorY(), SpringSpec.UNDERDAMPED_3_8_HZ);
         float opening = this.easedProgress(this.openedAtNanos, 220);
         boolean openingInProgress = this.progress(this.openedAtNanos, 220) < 1.0F;
         this.ui.setEnabled(!openingInProgress && !this.closing);
         if (this.ui.enabled()) {
            this.processImmediateInput();
         }

         if (!KothCombatClient.eventsDisabled) {
            float closingOpacity = this.closing ? 1.0F - this.easedProgress(this.closingAtNanos, 180) : 1.0F;
            float visible = Math.min(opening, closingOpacity);
            this.zoom = 0.985F + 0.015F * visible;
            this.openingOpacity = visible;
            this.verticalOffset = 10.0F * (1.0F - visible);
            this.layerOpacity = 1.0F;
            this.backdrop = renderer.fullResolutionBackdrop;
            float backgroundProgress = Math.min(1.0F, this.progress(this.openedAtNanos, 160));
            renderer.drawBackdrop(renderer.halfResolutionBackdrop, 0.0F, 0.0F, width, height, 0.0F, backgroundProgress * closingOpacity);
            renderer.drawRoundedRect(0.0F, 0.0F, width, height, 0.0F, DashboardColors.multiplyAlpha(-1946157056, backgroundProgress * closingOpacity));
            float sidebarProgress = this.easedProgress(this.openedAtNanos, 220);
            this.localOffsetY = 4.0F * (1.0F - sidebarProgress);
            this.layerOpacity = sidebarProgress;
            this.renderSidebar(renderer);
            this.localOffsetY = 0.0F;
            this.layerOpacity = 1.0F;
            renderer.flush();
            float pageProgress = this.easedProgress(this.pageChangedAtNanos, 220);
            float slideX = this.pageTransitionDirection * 22.0F * (1.0F - pageProgress);
            float contentProgress = this.easedProgress(this.openedAtNanos + 35000000L, 220);
            this.localOffsetY = 4.0F * (1.0F - contentProgress);
            renderer.pushScissor(this.renderX(330.0F), this.renderY(30.0F), this.renderSize(1560.0F), this.renderSize(1020.0F));
            this.localOffsetX = slideX;
            this.layerOpacity = pageProgress * contentProgress;
            switch (this.page) {
               case Module:
                  this.renderModulePage(renderer);
                  break;
               case OVERLAYS:
                  this.renderOverlaysPage(renderer);
                  break;
               case CONFIGS:
                  this.renderConfigsPage(renderer);
                  break;
               case FRIENDS:
                  this.renderFriendsPage(renderer);
                  break;
               case SCRIPTS:
                  this.renderScriptsPage(renderer);
                  break;
               case EDITOR:
                  this.renderEditorPage(renderer);
            }

            this.localOffsetX = 0.0F;
            this.localOffsetY = 0.0F;
            this.layerOpacity = 1.0F;
            renderer.popScissor();
            renderer.flush();
            if (!this.modalOpen) {
               this.renderSettingPopups(renderer);
               this.renderConfigContextMenu(renderer);
               renderer.flush();
            }

            if (this.modalOpen) {
               this.renderConfigModal(renderer);
               renderer.flush();
            }

            this.ui.endFrame();
            this.animations.prune(600L);
            if (this.closing && this.progress(this.closingAtNanos, 180) >= 1.0F) {
               MinecraftRenderState.setScreen(null);
            }
         }
      }
   }

   private static float readMotionMultiplier() {
      try {
         return Math.max(0.0F, Float.parseFloat(System.getProperty("renderbase.kothcombat.motionMultiplier", "1")));
      } catch (NumberFormatException var1) {
         return 1.0F;
      }
   }

   private static int guiWidth() {
      return (int)Math.ceil(MinecraftClient.getInstance().getWindow().getFramebufferWidth() / 2.0);
   }

   private static int guiHeight() {
      return (int)Math.ceil(MinecraftClient.getInstance().getWindow().getFramebufferHeight() / 2.0);
   }

   private void updateCanvas() {
      this.canvas = LayoutMetrics.fit(guiWidth(), guiHeight(), 1920.0F, 1080.0F);
      this.viewportScale = this.canvas.scale();
      this.viewportLeft = this.canvas.offsetX();
      this.viewportTop = this.canvas.offsetY();
      float rasterScale = (float)(this.viewportScale * 2.0);
      if (this.svgTextures != null && Math.abs(rasterScale - this.iconRasterScale) > 0.001F) {
         this.svgTextures.invalidateSized();
         this.iconRasterScale = rasterScale;
      }
   }

   private void updateFrameClock() {
      long now = System.nanoTime();
      float elapsed = Math.min(0.05F, Math.max(0.0F, (float)(now - this.previousFrameNanos) / 1.0E9F));
      this.previousFrameNanos = now;
      this.deltaSeconds = elapsed;
   }

   private void layoutSidebarRows() {
      this.sidebarRows.clear();
      this.sidebarScroll = Math.max(
         0.0F, Math.min(this.sidebarScroll, Math.max(0.0F, this.sidebarContentHeight - DashboardLayout.availableContentHeight() + 40.0F))
      );
      float y = 147.0F - this.sidebarScroll;
      boolean searching = this.isModuleSearchActive();

      for (ModuleCategory moduleCategory : NameRegistry.categories()) {
         List<Module> features = searching ? this.filteredFeatures(moduleCategory) : NameRegistry.features(moduleCategory, false);
         float openness = this.animations
            .spring(
               UiId.ROOT.child("sidebar/ModuleCategory/" + moduleCategory.name()),
               "open",
               this.categoryOpenness.getOrDefault(moduleCategory, 0.0F),
               !searching && this.expandedCategory != moduleCategory ? 0.0F : 1.0F,
               SpringSpec.CRITICAL_4_5_HZ
            );
         this.categoryOpenness.put(moduleCategory, openness);
         this.categoryHeadingY.put(moduleCategory, y);
         this.sidebarRows.add(new FeatureRow(moduleCategory, null, y, 40.0F, 1.0F));
         y += 52.0F;
         float rowsHeight = features.size() * 32 * openness;
         if (rowsHeight > 0.5F) {
            for (int index = 0; index < features.size(); index++) {
               this.sidebarRows.add(new FeatureRow(moduleCategory, features.get(index), y + index * 32, 32.0F, openness));
            }
         }

         y += rowsHeight + 12.0F * openness;
      }

      this.sidebarContentHeight = y + this.sidebarScroll - 147.0F;
   }

   private DashboardCanvasPainter painter(UiRenderer renderer) {
      DashboardTransform transform = new DashboardTransform(
         this.viewportLeft,
         this.viewportTop,
         this.viewportScale,
         this.zoom,
         this.animationScale,
         this.pivotX,
         this.pivotY,
         this.localOffsetX,
         this.localOffsetY,
         this.verticalOffset
      );
      return new DashboardCanvasPainter(renderer, this.svgTextures, transform, this.backdrop, this.combinedOpacity(), this.iconRasterScale);
   }

   private float combinedOpacity() {
      return Math.max(0.0F, Math.min(1.0F, this.openingOpacity * this.layerOpacity));
   }

   private void renderSidebar(UiRenderer renderer) {
      this.painter(renderer).backdropPanel(30.0F, 30.0F, 270.0F, 1020.0F, 12.0F, -653521908, 0.0F, 0);
      this.painter(renderer).roundedIcon(DashboardIcon.SIDEBAR_GLOW, 30.0F, 30.0F, 270.0F, 80.0F, 12.0F, 1.0F, -1);
      this.painter(renderer).icon(DashboardIcon.LOGO, 143.0F, 48.0F, 44.0F, 44.0F, 1.0F, -1);
      float opacity = Math.max(0.0F, Math.min(1.0F, this.openingOpacity * this.layerOpacity));
      renderer.drawRoundedRect(
         this.renderX(30.0F),
         this.renderY(110.0F),
         this.renderSize(270.0F),
         this.renderSize(940.0F),
         this.renderSize(6.0F),
         this.renderSize(6.0F),
         this.renderSize(12.0F),
         this.renderSize(12.0F),
         DashboardColors.multiplyAlpha(100663295, opacity),
         this.renderSize(1.0F),
         DashboardColors.multiplyAlpha(452984831, opacity)
      );
      this.painter(renderer).text(FontAsset.INTER_SEMI_BOLD, "CATEGORIES", 42.0F, 122.0F, 11.0F, -2130706433);
      renderer.pushScissor(this.renderX(30.0F), this.renderY(140.0F), this.renderSize(270.0F), this.renderSize(DashboardLayout.availableContentHeight()));
      ModuleCategory heading = null;

      for (FeatureRow row : this.sidebarRows) {
         if (row.Module() == null) {
            this.renderCategoryHeading(
               renderer,
               42.0F,
               row.y(),
               246.0F,
               40.0F,
               row.moduleCategory().name,
               categoryIcon(row.moduleCategory()),
               this.isModuleSearchActive() || this.expandedCategory == row.moduleCategory(),
               true
            );
            heading = row.moduleCategory();
         } else if (row.moduleCategory() == heading) {
            boolean selected = this.page == DashboardPage.Module && row.Module() == this.selectedFeature;
            float enabled = this.animations
               .tween(
                  UiId.ROOT.child("sidebar/Module/" + NameRegistry.id(row.Module())),
                  "enabled",
                  row.Module().isEnabled() ? 1.0F : 0.0F,
                  row.Module().isEnabled() ? 1.0F : 0.0F,
                  TransitionSpec.DURATION_160_MS
               );
            float previousOpacity = this.layerOpacity;
            this.layerOpacity = this.layerOpacity * row.visibility();
            this.painter(renderer)
               .text(
                  FontAsset.INTER,
                  row.Module().getName(),
                  63.0F,
                  row.y() + 8.0F,
                  14.0F,
                  selected ? -1 : DashboardColors.interpolate(1090519039, -1275068417, enabled)
               );
            if (selected) {
               this.painter(renderer).roundedRect(270.0F, this.sidebarIndicatorY, 6.0F, 6.0F, 3.0F, DashboardColors.multiplyAlpha(-1, row.visibility()));
            }

            this.layerOpacity = previousOpacity;
         }
      }

      renderer.popScissor();
      this.sidebarFooterY = DashboardLayout.contentHeight();
      this.drawRule(renderer, 31.0F, this.sidebarFooterY - 12.0F, 268.0F, 1.0F, -13421773);
      this.renderSidebarLink(renderer, 42.0F, this.sidebarFooterY, "Configs", DashboardIcon.CONFIGS, this.page == DashboardPage.CONFIGS);
      this.renderSidebarLink(renderer, 42.0F, this.sidebarFooterY + 52.0F, "Friends", DashboardIcon.FRIENDS, this.page == DashboardPage.FRIENDS);
      this.renderSidebarLink(renderer, 42.0F, this.sidebarFooterY + 104.0F, "Overlays", DashboardIcon.OVERLAYS, this.page == DashboardPage.OVERLAYS);
      this.renderSidebarLink(renderer, 42.0F, this.sidebarFooterY + 156.0F, "Modify HUD", DashboardIcon.MODIFY_HUD, false);
   }

   private void renderCategoryHeading(
      UiRenderer renderer, float x, float y, float width, float height, CharSequence label, DashboardIcon icon, boolean selected, boolean chevron
   ) {
      float target = selected ? 1.0F : 0.0F;
      float tint = this.animations.tween(UiId.ROOT.child("sidebar/ModuleCategory").child(label), "tint", target, target, TransitionSpec.DURATION_160_MS);
      if (tint > 0.001F) {
         this.painter(renderer).roundedRect(x, y, width, height, 8.0F, DashboardColors.multiplyAlpha(268435455, tint));
      }

      int iconColor = DashboardColors.interpolate(-7368817, -1, tint);
      this.painter(renderer).icon(icon, x + 12.0F, y + 12.0F, 16.0F, 16.0F, 1.0F, iconColor);
      this.painter(renderer).text(FontAsset.INTER, label, x + 40.0F, y + 12.0F, 14.0F, DashboardColors.interpolate(-1275068417, -1, tint));
      if (chevron) {
         this.painter(renderer).icon(DashboardIcon.CHEVRON, x + width - 27.0F, y + 13.0F, 14.0F, 14.0F, 1.0F, iconColor);
      }
   }

   private void renderSidebarLink(UiRenderer renderer, float x, float y, String label, DashboardIcon icon, boolean selected) {
      float target = selected ? 1.0F : 0.0F;
      float tint = this.animations.tween(UiId.ROOT.child("sidebar/app/" + label), "tint", target, target, TransitionSpec.DURATION_160_MS);
      if (tint > 0.001F) {
         this.painter(renderer).roundedRect(x, y, 246.0F, 40.0F, 8.0F, DashboardColors.multiplyAlpha(268435455, tint));
      }

      this.painter(renderer).text(FontAsset.INTER, label, x + 12.0F, y + 12.0F, 14.0F, DashboardColors.interpolate(-1275068417, -1, tint));
      this.painter(renderer).icon(icon, x + 214.0F, y + 10.0F, 20.0F, 20.0F, 1.0F, DashboardColors.interpolate(-5000269, -1, tint));
   }

   private void renderModulePage(UiRenderer renderer) {
      this.layoutSettings();
      this.painter(renderer).backdropPanel(330.0F, 30.0F, 1560.0F, 52.0F, 8.0F, -435418100, 0.0F, 0);
      boolean searchShown = this.textFocus == TextInputFocus.MODULE_SEARCH || this.isModuleSearchActive();
      float target = searchShown ? 1.0F : 0.0F;
      float searchOpacity = this.animations.tween(UiId.ROOT.child("Module/search"), "shown", target, target, TransitionSpec.DURATION_140_MS);
      float previousOpacity = this.layerOpacity;
      if (searchOpacity < 0.999F) {
         this.layerOpacity = previousOpacity * (1.0F - searchOpacity);
         CharSequence title = this.moduleHeaderName();
         CharSequence description = this.moduleHeaderDescription();
         float titleWidth = this.painter(renderer).textWidth(FontAsset.INTER, title, 14.0F) + 16.0F;
         this.painter(renderer).roundedRect(342.0F, 42.0F, titleWidth, 28.0F, 4.0F, 268435455);
         this.painter(renderer).text(FontAsset.INTER, title, 350.0F, 48.0F, 14.0F, -1);
         this.drawRule(renderer, 358.0F + titleWidth, 50.0F, 1.0F, 12.0F, 452984831);
         this.painter(renderer).text(FontAsset.INTER, description, 374.0F + titleWidth, 48.5F, 13.0F, -2130706433);
      }

      if (searchOpacity > 0.001F) {
         this.layerOpacity = previousOpacity * searchOpacity;
         this.renderModuleSearch(renderer);
      }

      this.layerOpacity = previousOpacity;
      if (this.selectedFeature != null) {
         if (this.selectedFeature.isKeybindable()) {
            this.renderFeatureBinding(renderer);
         }

         this.renderSettingsRows(renderer);
      }
   }

   private void renderOverlaysPage(UiRenderer renderer) {
      new DashboardWidgetRenderer(this.painter(renderer)).section(330.0F, 30.0F, 1560.0F, 398.0F, 36.0F, "Overlays");
      this.painter(renderer)
         .text(FontAsset.INTER, "Choose which overlays appear in-game. Right-click one to open its settings.", 346.0F, 78.0F, 12.5F, -2130706433);
      List<Module> overlays = NameRegistry.overlays();

      for (int index = 0; index < overlays.size(); index++) {
         Module Module = overlays.get(index);
         this.renderOverlayCard(renderer, Module, DashboardLayout.moduleCard(index), Module == this.selectedOverlay);
      }

      this.layoutSettings();
      if (this.selectedOverlay != null) {
         this.renderSettingsRows(renderer);
      }
   }

   private void renderFriendsPage(UiRenderer renderer) {
      this.painter(renderer).backdropPanel(330.0F, 30.0F, 1560.0F, 1020.0F, 12.0F, -234091508, 1.0F, -14408668);
      this.renderPageHeader(renderer, "Friends", "Players KOTH will never target", "Search friends...", false);
      List<String> friends = this.filteredFriends();
      new DashboardWidgetRenderer(this.painter(renderer)).rightAlignedText(FontAsset.INTER, friends.size() + " friends", 1866.0F, 123.0F, 13.0F, 1728053247);
      boolean focused = this.textFocus == TextInputFocus.FRIEND_NAME;
      float target = focused ? 1.0F : 0.0F;
      float focus = this.animations.tween(UiId.ROOT.child("friends/add"), "focus", target, target, TransitionSpec.DURATION_140_MS);
      this.painter(renderer).panel(354.0F, 112.0F, 380.0F, 37.0F, 6.0F, 234881023, 1.0F, DashboardColors.interpolate(-14408668, 1509949439, focus));
      String label = this.friendName.isEmpty() && !focused ? "Add a player by name..." : this.friendName;
      this.painter(renderer)
         .text(FontAsset.INTER, label, 370.0F, 123.5F, 13.0F, this.friendName.isEmpty() ? DashboardColors.interpolate(1308622847, 872415231, focus) : -1);
      if (focused && caretVisible()) {
         float x = 370.0F + this.painter(renderer).textWidth(FontAsset.INTER, this.friendName, 13.0F);
         this.drawRule(renderer, x, 122.0F, 1.5F, 17.0F, -1);
      }

      this.painter(renderer).roundedRect(742.0F, 112.0F, 86.0F, 37.0F, 6.0F, this.friendName.isBlank() ? 184549375 : -335544321);
      new DashboardWidgetRenderer(this.painter(renderer))
         .centeredText(FontAsset.INTER_SEMI_BOLD, "Add", 785.0F, 123.5F, 13.0F, this.friendName.isBlank() ? -1711276033 : -15987700);
      int count = Math.min(friends.size(), 12);

      for (int index = 0; index < count; index++) {
         this.renderFriendCard(renderer, friends.get(index), 354 + index % 4 * 383, 171 + index / 4 * 96, 367.0F, 80.0F);
      }

      if (friends.isEmpty()) {
         new DashboardWidgetRenderer(this.painter(renderer))
            .centeredText(
               FontAsset.INTER,
               this.friendSearch.isEmpty() ? "No friends yet — add one above." : "No friends match that search.",
               1110.0F,
               500.0F,
               14.0F,
               -2130706433
            );
      }
   }

   private void renderScriptsPage(UiRenderer renderer) {
      this.painter(renderer).backdropPanel(330.0F, 30.0F, 1560.0F, 1020.0F, 12.0F, -234091508, 1.0F, -14408668);
      this.renderPageHeader(renderer, "Scripts", "Browse, enable and manage your scripts", "Search scripts...", true);
      this.renderSegmentedControl(renderer, "scripts/segment", 354.0F, 112.0F, 164.0F, 37.0F, this.publicScripts, "Public", "Private", true);
      List<ScriptCard> scripts = this.filteredScripts();
      new DashboardWidgetRenderer(this.painter(renderer)).rightAlignedText(FontAsset.INTER, scripts.size() + " scripts", 1866.0F, 123.0F, 13.0F, 1728053247);
      int count = Math.min(scripts.size(), 6);

      for (int index = 0; index < count; index++) {
         this.renderScriptCard(renderer, scripts.get(index), 354 + index % 3 * 509, 165 + index / 3 * 160, 493.0F, 144.0F);
      }

      this.renderNewCard(renderer, 354 + count % 3 * 509, 165 + count / 3 * 160, 493.0F, 144.0F, "New Script");
   }

   private void renderEditorPage(UiRenderer renderer) {
      this.painter(renderer).backdropPanel(330.0F, 30.0F, 1560.0F, 1020.0F, 12.0F, -234091508, 1.0F, -14408668);
      this.drawRule(renderer, 330.0F, 95.0F, 1560.0F, 1.0F, -14408668);
      this.painter(renderer).roundedRect(354.0F, 47.0F, 32.0F, 32.0F, 8.0F, 234881023);
      this.painter(renderer).icon(DashboardIcon.EDITOR_SCRIPT, 361.0F, 54.0F, 18.0F, 18.0F, 1.0F, -1);
      String name = this.selectedScriptIndex >= 0 ? this.scriptCards.get(this.selectedScriptIndex).name : "New Script";
      String language = this.selectedScriptIndex >= 0 ? this.scriptCards.get(this.selectedScriptIndex).typeLabel : "Lua";
      boolean published = this.selectedScriptIndex < 0 || this.scriptCards.get(this.selectedScriptIndex).publicVisibility;
      this.painter(renderer).text(FontAsset.INTER_SEMI_BOLD, name, 398.0F, 53.5F, 16.0F, -1);
      float nameRight = 398.0F + this.painter(renderer).textWidth(FontAsset.INTER_SEMI_BOLD, name, 16.0F);
      float languageWidth = Math.max(39.0F, this.painter(renderer).textWidth(FontAsset.INTER, language, 12.0F) + 18.0F);
      float languageX = nameRight + 12.0F;
      this.painter(renderer).roundedRect(languageX, 52.0F, languageWidth, 22.0F, 6.0F, 234881023);
      new DashboardWidgetRenderer(this.painter(renderer)).centeredText(FontAsset.INTER, language, languageX + languageWidth * 0.5F, 56.0F, 12.0F, -1711276033);
      String visibility = published ? "Public" : "Private";
      float visibilityWidth = this.painter(renderer).textWidth(FontAsset.INTER, visibility, 11.0F) + 34.0F;
      float visibilityX = languageX + languageWidth + 12.0F;
      this.painter(renderer).roundedRect(visibilityX, 52.5F, visibilityWidth, 21.0F, 6.0F, 234881023);
      this.painter(renderer).icon(published ? DashboardIcon.PUBLIC : DashboardIcon.PRIVATE, visibilityX + 8.0F, 57.0F, 12.0F, 12.0F, 1.0F, -1);
      this.painter(renderer).text(FontAsset.INTER, visibility, visibilityX + 25.0F, 56.5F, 11.0F, -1929379841);
      this.painter(renderer).panel(1610.0F, 46.0F, 93.0F, 34.0F, 8.0F, 184549375, 1.0F, -14408668);
      this.painter(renderer).icon(DashboardIcon.EDITOR_IMPORT, 1622.0F, 55.0F, 16.0F, 16.0F, 1.0F, -1);
      this.painter(renderer).text(FontAsset.INTER, "Import", 1646.0F, 55.5F, 13.0F, -1191182337);
      this.painter(renderer).panel(1713.0F, 46.5F, 62.0F, 33.0F, 8.0F, 184549375, 1.0F, -14408668);
      new DashboardWidgetRenderer(this.painter(renderer)).centeredText(FontAsset.INTER, "Save", 1744.0F, 55.5F, 13.0F, -1191182337);
      this.painter(renderer).roundedRect(1785.0F, 46.5F, 81.0F, 33.0F, 8.0F, -335544321);
      this.painter(renderer).icon(DashboardIcon.EDITOR_RUN, 1795.0F, 56.0F, 14.0F, 14.0F, 1.0F, -1);
      this.painter(renderer).text(FontAsset.INTER_SEMI_BOLD, "Compile", 1815.0F, 55.5F, 12.0F, -15987700);
      this.painter(renderer).roundedRect(330.0F, 96.0F, 56.0F, 844.0F, 0.0F, 100663295);
      String[] lines = this.editor.lines();
      this.editor.setCharacterAdvance(this.painter(renderer).textWidth(FontAsset.JETBRAINS_MONO, "M", 13.0F));
      float firstLine = this.animations
         .spring(UiId.ROOT.child("editor/scroll"), "line", this.editor.displayedFirstLine(), this.editor.firstVisibleLine(), SpringSpec.UNDERDAMPED_3_3_HZ);
      this.editor.setDisplayedFirstLine(firstLine);
      renderer.pushScissor(this.renderX(330.0F), this.renderY(96.0F), this.renderSize(1560.0F), this.renderSize(844.0F));
      int visibleLines = DashboardLayout.visibleEditorLines();
      int first = Math.max(0, (int)Math.floor(this.editor.displayedFirstLine()));
      int end = Math.min(lines.length, first + visibleLines + 2);
      int caretLine = this.editor.caretLine();
      float pulse = this.editorPulseStartedNanos == 0L ? -1.0F : this.progress(this.editorPulseStartedNanos, 720);
      if (this.textFocus == TextInputFocus.EDITOR && caretLine >= first && caretLine < end) {
         float y = 108.0F + (caretLine - this.editor.displayedFirstLine()) * 23.0F;
         float wash = this.animations.tween(UiId.ROOT.child("editor/active-line"), "wash", 1.0F, 1.0F, TransitionSpec.DURATION_140_MS);
         this.painter(renderer).roundedRect(386.0F, y, 1504.0F, 23.0F, 0.0F, DashboardColors.multiplyAlpha(234881023, wash));
      }

      this.renderEditorSelection(renderer, lines, first, end);

      for (int line = first; line < end; line++) {
         float y = 112.0F + (line - this.editor.displayedFirstLine()) * 23.0F;
         new DashboardWidgetRenderer(this.painter(renderer))
            .rightAlignedText(FontAsset.JETBRAINS_MONO, Integer.toString(line + 1), 372.0F, y, 13.0F, 1090519039);
         this.renderSyntaxLine(renderer, lines[line], 402.0F, y);
         this.renderEditorCompilePulse(renderer, lines[line], 402.0F, y, line - first, pulse);
      }

      if (this.textFocus == TextInputFocus.EDITOR && caretVisible() && caretLine >= first && caretLine < first + visibleLines + 1) {
         float x = 402.0F + this.painter(renderer).textWidth(FontAsset.JETBRAINS_MONO, this.editor.linePrefix(), 13.0F);
         float y = 111.0F + (caretLine - this.editor.displayedFirstLine()) * 23.0F;
         this.drawRule(renderer, x, y, 1.5F, 17.0F, -1);
      }

      new DashboardWidgetRenderer(this.painter(renderer)).editorScrollbar(lines.length, this.editor.displayedFirstLine());
      renderer.popScissor();
      if (pulse >= 1.0F) {
         this.editorPulseStartedNanos = 0L;
      }

      this.painter(renderer).roundedRect(330.0F, 940.0F, 1560.0F, 110.0F, 0.0F, 100663295);
      this.drawRule(renderer, 330.0F, 940.0F, 1560.0F, 1.0F, -14408668);
      this.painter(renderer).text(FontAsset.INTER, "Output", 354.0F, 954.0F, 12.0F, -2130706433);
      String status = this.editorStatusText(language);
      new DashboardWidgetRenderer(this.painter(renderer)).rightAlignedText(FontAsset.INTER, status, 1866.0F, 954.0F, 12.0F, 1509949439);
      int count = Math.min(3, this.editorOutput.size());
      int start = Math.max(0, this.editorOutput.size() - count);

      for (int index = 0; index < count; index++) {
         int color = index == 0 ? -1711276033 : (index == 1 ? 1946157055 : 1728053247);
         this.painter(renderer).text(FontAsset.JETBRAINS_MONO, "> " + this.editorOutput.get(start + index), 354.0F, 978 + index * 20, 12.0F, color);
      }
   }

   private String editorStatusText(String language) {
      int line = this.editor.caretLine() + 1;
      int column = this.editor.caretColumn() + 1;
      String status = this.editor.isSaved() ? "Saved" : "Modified";
      return language + " · UTF-8 · Ln " + line + ", Col " + column + " · " + status;
   }

   private void renderEditorSelection(UiRenderer renderer, String[] lines, int first, int end) {
      if (this.editor.hasSelection()) {
         int selectionStart = this.editor.selectionStart();
         int selectionEnd = this.editor.selectionEnd();
         int offset = 0;

         for (int line = 0; line < first; line++) {
            offset += lines[line].length() + 1;
         }

         int color = this.textFocus == TextInputFocus.EDITOR ? 956301311 : 620756991;

         for (int line = first; line < end; line++) {
            String text = lines[line];
            int lineEnd = offset + text.length();
            if (selectionEnd > offset && selectionStart <= lineEnd) {
               int left = Math.max(0, Math.min(text.length(), selectionStart - offset));
               int right = Math.max(0, Math.min(text.length(), selectionEnd - offset));
               boolean newlineSelected = line < lines.length - 1 && selectionEnd > lineEnd;
               float x = 402.0F + this.painter(renderer).textWidth(FontAsset.JETBRAINS_MONO, text.substring(0, left), 13.0F);
               float width = this.painter(renderer).textWidth(FontAsset.JETBRAINS_MONO, text.substring(left, Math.max(left, right)), 13.0F);
               if (newlineSelected) {
                  width += this.editor.characterAdvance();
               }

               if (width > 0.01F) {
                  float y = 108.0F + (line - this.editor.displayedFirstLine()) * 23.0F;
                  this.painter(renderer).roundedRect(x, y, width, 23.0F, 0.0F, color);
               }
            }

            offset = lineEnd + 1;
         }
      }
   }

   private void renderSyntaxLine(UiRenderer renderer, String text, float x, float y) {
      if (text.stripLeading().startsWith("--")) {
         this.painter(renderer).text(FontAsset.JETBRAINS_MONO_ITALIC, text, x, y, 13.0F, 1476395007);
      } else {
         float cursor = x;
         int start = 0;

         while (start < text.length()) {
            char first = text.charAt(start);
            int end = start + 1;
            FontAsset font = FontAsset.JETBRAINS_MONO;
            if (Character.isWhitespace(first)) {
               while (end < text.length() && Character.isWhitespace(text.charAt(end))) {
                  end++;
               }

               cursor += this.painter(renderer).textWidth(font, text.substring(start, end), 13.0F);
               start = end;
            } else {
               int color;
               if (first == '"' || first == '\'') {
                  boolean escaped = false;

                  while (end < text.length()) {
                     char character = text.charAt(end++);
                     if (character == first && !escaped) {
                        break;
                     }

                     escaped = character == '\\' && !escaped;
                     if (character != '\\') {
                        escaped = false;
                     }
                  }

                  color = -1627389953;
               } else if (!Character.isDigit(first)) {
                  if (!Character.isLetter(first) && first != '_') {
                     color = -2130706433;
                  } else {
                     while (end < text.length() && (Character.isLetterOrDigit(text.charAt(end)) || text.charAt(end) == '_')) {
                        end++;
                     }

                     String token = text.substring(start, end);
                     if (EDITOR_KEYWORDS.contains(token)) {
                        font = FontAsset.JETBRAINS_MONO_MEDIUM;
                        color = -218103809;
                     } else {
                        int next = end;

                        while (next < text.length() && Character.isWhitespace(text.charAt(next))) {
                           next++;
                        }

                        color = next < text.length() && text.charAt(next) == '(' ? -771751937 : -637534209;
                     }
                  }
               } else {
                  while (end < text.length() && (Character.isDigit(text.charAt(end)) || text.charAt(end) == '.')) {
                     end++;
                  }

                  color = -1191182337;
               }

               String token = text.substring(start, end);
               this.painter(renderer).text(font, token, cursor, y, 13.0F, color);
               cursor += this.painter(renderer).textWidth(font, token, 13.0F);
               start = end;
            }
         }
      }
   }

   private void renderEditorCompilePulse(UiRenderer renderer, String text, float x, float y, int row, float progress) {
      if (!(progress < 0.0F) && !(progress >= 1.0F) && !text.isEmpty()) {
         FontAsset font = text.stripLeading().startsWith("--") ? FontAsset.JETBRAINS_MONO_ITALIC : FontAsset.JETBRAINS_MONO;
         float width = this.painter(renderer).textWidth(font, text, 13.0F);
         if (!(width <= 0.0F)) {
            int strips = Math.max(1, (int)Math.ceil(width / 12.0F));

            for (int index = 0; index < strips; index++) {
               float phase = progress * 1.75F - row * 0.035F - index * 0.018F;
               if (!(phase <= 0.0F) && !(phase >= 0.42F)) {
                  float triangle = 1.0F - Math.abs(phase - 0.21F) / 0.21F;
                  float opacity = triangle * triangle * 0.76F;
                  float stripX = x + index * 12.0F;
                  float stripWidth = Math.min(10.0F, x + width - stripX);
                  if (!(stripWidth <= 0.0F)) {
                     renderer.pushScissor(this.renderX(stripX), this.renderY(y - 3.0F), this.renderSize(stripWidth), this.renderSize(23.0F));
                     this.painter(renderer).text(font, text, x, y, 13.0F, DashboardColors.multiplyAlpha(-1, opacity));
                     renderer.popScissor();
                  }
               }
            }
         }
      }
   }

   private void renderConfigsPage(UiRenderer renderer) {
      this.painter(renderer).backdropPanel(330.0F, 30.0F, 1560.0F, 1020.0F, 12.0F, -234091508, 1.0F, -14408668);
      this.renderPageHeader(renderer, "Configs", "Browse, search and manage your configurations", "Search configs...", false);
      this.renderSegmentedControl(
         renderer, "configs/segment", 354.0F, 112.0F, 190.0F, 37.0F, !this.browsePublicConfigs, "Your configs", "Browse", 104.0F, true, configsAvailable()
      );
      List<ConfigCard> cards = this.filteredConfigs();
      new DashboardWidgetRenderer(this.painter(renderer)).rightAlignedText(FontAsset.INTER, cards.size() + " configs", 1866.0F, 123.0F, 13.0F, 1728053247);
      if (this.copiesSourceId != null) {
         String label = "Copies of " + this.copiesSourceName;
         this.copiesFilterWidth = this.painter(renderer).textWidth(FontAsset.INTER, label, 13.0F) + 50.0F;
         boolean hovered = this.containsPointer(556.0F, 112.0F, this.copiesFilterWidth, 37.0F);
         this.painter(renderer).panel(556.0F, 112.0F, this.copiesFilterWidth, 37.0F, 8.0F, 184549375, 1.0F, hovered ? 872415231 : 268435455);
         this.painter(renderer).text(FontAsset.INTER, label, 570.0F, 123.0F, 13.0F, -637534209);
         this.drawGlyph(renderer, 57778, 556.0F + this.copiesFilterWidth - 28.0F, 122.0F, 14.0F, hovered ? -1 : -2130706433);
      }

      this.configScroll = Math.max(0.0F, Math.min(this.configScroll, this.maximumConfigScroll(cards.size())));
      renderer.pushScissor(this.renderX(330.0F), this.renderY(157.0F), this.renderSize(1560.0F), this.renderSize(885.0F));

      for (int index = 0; index < cards.size(); index++) {
         float y = this.configCardY(index);
         if (configCardVisible(y)) {
            this.renderConfigCard(renderer, cards.get(index), 354 + index % 3 * 509, y);
         }
      }

      if (this.canShowNewConfigCard()) {
         int indexx = cards.size();
         float y = this.configCardY(indexx);
         if (configCardVisible(y)) {
            this.renderNewCard(renderer, 354 + indexx % 3 * 509, y, 493.0F, 144.0F, "New Config");
         }
      }

      renderer.popScissor();
   }

   private static boolean configsAvailable() {
      return KothCombatClient.ModuleConfig != null && KothCombatClient.ModuleConfig.isAvailable();
   }

   private boolean canShowNewConfigCard() {
      return !this.browsePublicConfigs && this.copiesSourceId == null;
   }

   private float configCardY(int index) {
      return 165.0F + index / 3 * 160 - this.configScroll;
   }

   private static boolean configCardVisible(float y) {
      return y + 144.0F >= 157.0F && y <= 1042.0F;
   }

   private float maximumConfigScroll(int count) {
      int cells = count + (this.canShowNewConfigCard() ? 1 : 0);
      int rows = (cells + 2) / 3;
      return Math.max(0.0F, rows * 160 - 16 - 877.0F);
   }

   private List<ConfigCard> filteredConfigs() {
      String query = this.configSearch.toLowerCase(Locale.ROOT).trim();
      List<ConfigCard> result = new ArrayList<>();

      for (ConfigCard card : this.configCards) {
         if (this.browsePublicConfigs == card.publicVisibility
            && (this.browsePublicConfigs || this.copiesSourceId == null || this.copiesSourceId.equals(card.sourceId))
            && (
               query.isEmpty()
                  || card.name.toLowerCase(Locale.ROOT).contains(query)
                  || card.serverLabel.toLowerCase(Locale.ROOT).contains(query)
                  || card.author.toLowerCase(Locale.ROOT).contains(query)
            )) {
            result.add(card);
         }
      }

      return result;
   }

   private ConfigCardRules configRules() {
      return new ConfigCardRules(this.configCards, DashboardController::configsAvailable);
   }

   private void renderConfigCard(UiRenderer renderer, ConfigCard card, float x, float y) {
      this.renderCardBackground(renderer, "cards/config/" + card.id, x, y, 493.0F, 144.0F, card.selected);
      this.painter(renderer).roundedRect(x + 16.0F, y + 16.0F, 24.0F, 24.0F, 6.0F, 268435455);
      if (card.serverIcon != null) {
         renderer.drawImage(
            card.serverIcon,
            this.renderX(x + 16.0F),
            this.renderY(y + 16.0F),
            this.renderSize(24.0F),
            this.renderSize(24.0F),
            this.renderSize(6.0F),
            Math.max(0.0F, Math.min(1.0F, this.openingOpacity * this.layerOpacity))
         );
      } else {
         this.painter(renderer).icon(DashboardIcon.WORLD, x + 21.0F, y + 21.0F, 14.0F, 14.0F, 1.0F, -1);
      }

      this.painter(renderer).text(FontAsset.INTER_SEMI_BOLD, card.name, x + 48.0F, y + 19.5F, 15.0F, -1);
      float badgeRight = x + 477.0F;
      ConfigCardRules rules = this.configRules();
      if (rules.hasLocalLoadTarget(card)) {
         UiRect menu = DashboardLayout.configMenuButton(x, y);
         boolean hovered = card.id.equals(this.contextMenuCardId) || this.containsPointer(menu.x(), menu.y(), menu.width(), menu.height());
         this.painter(renderer).icon(DashboardIcon.MORE, menu.x() + 1.0F, menu.y() + 1.0F, 20.0F, 20.0F, 1.0F, hovered ? -1 : -2130706433);
         badgeRight = x + 447.0F;
      }

      if (card.selected) {
         this.painter(renderer).roundedRect(badgeRight - 65.0F, y + 17.0F, 65.0F, 22.0F, 4.0F, 268435455);
         this.painter(renderer).roundedRect(badgeRight - 57.0F, y + 25.0F, 6.0F, 6.0F, 3.0F, -637534209);
         this.painter(renderer).text(FontAsset.INTER, "Active", badgeRight - 45.0F, y + 21.0F, 12.0F, -637534209);
      } else if (card.publicVisibility) {
         int copies = card.owned ? 0 : rules.copyCount(card);
         String label = card.owned ? "Yours" : (copies > 1 ? copies + " copies" : (copies == 1 ? "Added" : ""));
         if (!label.isEmpty()) {
            float width = this.painter(renderer).textWidth(FontAsset.INTER, label, 12.0F) + 20.0F;
            this.painter(renderer).roundedRect(badgeRight - width, y + 17.0F, width, 22.0F, 4.0F, 268435455);
            this.painter(renderer).text(FontAsset.INTER, label, badgeRight + 10.0F - width, y + 21.0F, 12.0F, -637534209);
         }
      }

      float textRight = x + 477.0F;
      if (!card.publicVisibility && configsAvailable()) {
         textRight = this.renderConfigPublishingBadge(renderer, card, textRight, y) - 12.0F;
      }

      float textX = x + 16.0F;
      boolean first = true;
      String attribution = card.publicVisibility ? "by " + card.author : (card.sourceAuthor.isBlank() ? "" : "from " + card.sourceAuthor);

      for (String label : new String[]{card.serverLabel, attribution, card.updatedLabel}) {
         if (!label.isBlank()) {
            float width = this.painter(renderer).textWidth(FontAsset.INTER, label, 12.0F);
            if (textX + (first ? 0 : 11) + width > textRight) {
               break;
            }

            if (!first) {
               this.painter(renderer).roundedRect(textX, y + 59.5F, 3.0F, 3.0F, 1.5F, -2130706433);
               textX += 11.0F;
            }

            this.painter(renderer).text(FontAsset.INTER, label, textX, y + 54.0F, 12.0F, -2130706433);
            textX += width + 8.0F;
            first = false;
         }
      }

      this.drawRule(renderer, x + 16.0F, y + 82.0F, 461.0F, 1.0F, -14671840);
      ConfigPrimaryAction primary = rules.primaryAction(card);
      ConfigPrimaryAction secondary = this.secondaryConfigAction(card);
      this.renderConfigButton(renderer, card, primary, ConfigCardLayout.primaryButton(x, y, secondary), true);
      if (secondary != null) {
         this.renderConfigButton(renderer, card, secondary, ConfigCardLayout.secondaryButton(x, y, secondary), secondary.isGetUpdate());
      }
   }

   private ConfigPrimaryAction secondaryConfigAction(ConfigCard card) {
      if (!card.publicVisibility) {
         if (card.selected) {
            return ConfigPrimaryAction.SAVE;
         } else {
            return card.updateAvailable ? ConfigPrimaryAction.GET_UPDATE : null;
         }
      } else if (card.owned) {
         return ConfigPrimaryAction.UNPUBLISH;
      } else {
         ConfigCardRules rules = this.configRules();
         ConfigCard copy = rules.copyCount(card) == 1 ? rules.firstCopy(card) : null;
         return copy != null && copy.updateAvailable ? ConfigPrimaryAction.GET_UPDATE : null;
      }
   }

   private float renderConfigPublishingBadge(UiRenderer renderer, ConfigCard card, float right, float y) {
      String label;
      int dotColor;
      if (card.isPublished() && card.publishedChanges) {
         label = "Unpublished changes";
         dotColor = -18176;
      } else if (card.isPublished()) {
         label = "Public";
         dotColor = 0;
      } else {
         if (!card.updateAvailable) {
            return right + 12.0F;
         }

         label = "Update available";
         dotColor = -637534209;
      }

      float width = this.painter(renderer).textWidth(FontAsset.INTER, label, 11.0F) + 34.0F;
      float x = right - width;
      this.painter(renderer).roundedRect(x, y + 50.5F, width, 21.0F, 6.0F, 234881023);
      if (dotColor == 0) {
         this.painter(renderer).icon(DashboardIcon.PUBLIC, x + 8.0F, y + 55.0F, 12.0F, 12.0F, 1.0F, -1);
      } else {
         this.painter(renderer).roundedRect(x + 11.0F, y + 58.0F, 6.0F, 6.0F, 3.0F, dotColor);
      }

      this.painter(renderer).text(FontAsset.INTER, label, x + 25.0F, y + 54.0F, 11.0F, -1929379841);
      return x;
   }

   private void renderConfigButton(UiRenderer renderer, ConfigCard card, ConfigPrimaryAction action, UiRect bounds, boolean emphasized) {
      boolean confirmation = this.isConfirmationActive(card.id + "/" + action.name());
      String status = this.isConfigStatusActive(card.id) ? this.statusMessage : "";
      this.painter(renderer)
         .panel(bounds.x(), bounds.y(), bounds.width(), bounds.height(), 6.0F, confirmation ? 654273387 : (emphasized ? 452984831 : 184549375), 1.0F, 268435455);
      String label = confirmation ? action.confirmationLabel : (!status.isEmpty() && action.isSave() ? status : action.label);
      new DashboardWidgetRenderer(this.painter(renderer))
         .centeredText(
            FontAsset.INTER, label, bounds.x() + bounds.width() / 2.0F, bounds.y() + 8.0F, 13.0F, confirmation ? -38037 : (emphasized ? -1 : -1711276033)
         );
   }

   private boolean isConfirmationActive(String id) {
      return id.equals(this.pendingConfirmationId) && System.currentTimeMillis() - this.confirmationStartedAtMillis < 3000L;
   }

   private boolean isConfigStatusActive(String id) {
      return id.equals(this.statusConfigId) && System.currentTimeMillis() - this.statusStartedAtMillis < 1500L;
   }

   private UiRect configContextMenuBounds(ConfigCard card) {
      float height = this.configRules().menuActions(card).size() * 30.0F + 8.0F;
      float x = this.contextMenuAnchor.x() + this.contextMenuAnchor.width() - 188.0F;
      float y = this.contextMenuAnchor.y() + this.contextMenuAnchor.height() + 6.0F;
      if (y + height > 1042.0F) {
         y = this.contextMenuAnchor.y() - 6.0F - height;
      }

      return new UiRect(x, y, 188.0F, height);
   }

   private void renderConfigContextMenu(UiRenderer renderer) {
      ConfigCard card = this.page == DashboardPage.CONFIGS ? this.findConfig(this.contextMenuCardId) : null;
      if (card != null) {
         List<ConfigMenuAction> actions = this.configRules().menuActions(card);
         UiRect bounds = this.configContextMenuBounds(card);
         float opacity = this.easedProgress(this.contextMenuOpenedAtNanos, 140);
         this.drawShadow(
            renderer, bounds.x(), bounds.y() + 4.0F, bounds.width(), bounds.height(), 8.0F, 16.0F, DashboardColors.multiplyAlpha(1711276032, opacity)
         );
         this.painter(renderer)
            .panel(
               bounds.x(),
               bounds.y(),
               bounds.width(),
               bounds.height(),
               8.0F,
               DashboardColors.multiplyAlpha(-15987700, opacity),
               1.0F,
               DashboardColors.multiplyAlpha(-14408668, opacity)
            );

         for (int index = 0; index < actions.size(); index++) {
            ConfigMenuAction action = actions.get(index);
            float y = bounds.y() + 4.0F + index * 30.0F;
            boolean confirmation = this.isConfirmationActive(card.id + "/menu/" + action.name());
            boolean hovered = this.rawContainsPointer(bounds.x() + 4.0F, y, bounds.width() - 8.0F, 30.0F);
            if (confirmation || hovered) {
               this.painter(renderer)
                  .roundedRect(
                     bounds.x() + 4.0F, y, bounds.width() - 8.0F, 30.0F, 5.0F, DashboardColors.multiplyAlpha(confirmation ? 654273387 : 352321535, opacity)
                  );
            }

            String label = confirmation ? action.confirmationLabel(card) : action.label;
            int color = !action.destructive && !confirmation ? -637534209 : -38037;
            this.painter(renderer).text(FontAsset.INTER, label, bounds.x() + 14.0F, y + 8.0F, 13.0F, DashboardColors.multiplyAlpha(color, opacity));
         }
      }
   }

   private float modalProgress() {
      float time = Math.min(1.0F, Math.max(0.0F, (float)(System.nanoTime() - this.modalOpenedAtNanos) / 2.4E8F));
      return AnimationRegistry.ease(time, TransitionSpec.DURATION_240_MS);
   }

   private void renderConfigModal(UiRenderer renderer) {
      float progress = this.modalProgress();
      float dimming = this.easedProgress(this.modalOpenedAtNanos, 160);
      this.painter(renderer).roundedRect(0.0F, 0.0F, 1920.0F, 1080.0F, 0.0F, DashboardColors.multiplyAlpha(-1946157056, dimming));
      this.pivotX = 960.0F;
      this.pivotY = 540.0F;
      this.animationScale = 0.98F + 0.02F * progress;
      this.layerOpacity = progress;
      this.localOffsetY = 8.0F * (1.0F - progress);
      float x = 680.0F;
      float y = 311.0F;
      this.drawShadow(renderer, x, y + 16.0F, 560.0F, 459.0F, 12.0F, 40.0F, Integer.MIN_VALUE);
      this.painter(renderer).panel(x, y, 560.0F, 459.0F, 12.0F, -15987700, 1.0F, -14408668);
      boolean publishing = this.modalMode == ConfigModalMode.PUBLISH || this.modalMode == ConfigModalMode.UPDATE;

      String title = switch (this.modalMode) {
         case NEW -> "New Config";
         case EDIT -> "Edit Config";
         case COPY -> "Add Another Copy";
         case PUBLISH -> "Publish Config";
         case UPDATE -> "Update Public Config";
      };
      this.painter(renderer).text(FontAsset.INTER_SEMI_BOLD, title, x + 24.0F, y + 24.0F, 18.0F, -1);

      String description = switch (this.modalMode) {
         case NEW -> "Save your current settings as a new configuration";
         case EDIT -> this.modalCard != null && this.modalCard.selected
            ? "Saves these details and your current settings"
            : "Rename or describe this configuration";
         case COPY -> "Keeps your current copy and adds a fresh one, then loads it";
         case PUBLISH -> "Share a snapshot. Later changes stay private until you update it";
         case UPDATE -> "Replace the public version with this config's current settings";
      };
      this.painter(renderer).text(FontAsset.INTER, description, x + 24.0F, y + 49.0F, 13.0F, -2130706433);
      this.painter(renderer).roundedRect(x + 506.0F, y + 29.0F, 30.0F, 30.0F, 8.0F, 234881023);
      this.drawGlyph(renderer, 57778, x + 513.0F, y + 36.0F, 16.0F, -2130706433);
      this.drawRule(renderer, x, y + 84.0F, 560.0F, 1.0F, -14408668);
      this.painter(renderer).text(FontAsset.INTER, publishing ? "Public name" : "Name", x + 24.0F, y + 105.0F, 12.0F, -1711276033);
      float nameTarget = this.textFocus == TextInputFocus.MODAL_NAME ? 1.0F : 0.0F;
      float nameFocus = this.animations.tween(UiId.ROOT.child("modal/name"), "focus", nameTarget, nameTarget, TransitionSpec.DURATION_140_MS);
      this.painter(renderer).panel(x + 24.0F, y + 127.0F, 512.0F, 40.0F, 8.0F, 234881023, 1.0F, DashboardColors.interpolate(-14408668, 1509949439, nameFocus));
      this.painter(renderer)
         .text(
            FontAsset.INTER,
            this.modalName.isEmpty() ? "e.g. rage pvp" : this.modalName,
            x + 36.0F,
            y + 139.5F,
            13.0F,
            this.modalName.isEmpty() ? DashboardColors.interpolate(1308622847, 872415231, nameFocus) : -1
         );
      if (this.textFocus == TextInputFocus.MODAL_NAME && caretVisible()) {
         float caretX = x + 36.0F + this.painter(renderer).textWidth(FontAsset.INTER, this.modalName, 13.0F);
         this.drawRule(renderer, caretX, y + 137.0F, 1.5F, 17.0F, -1);
      }

      this.painter(renderer).text(FontAsset.INTER, "Type", x + 24.0F, y + 185.0F, 12.0F, -1711276033);
      this.renderTypeChoice(renderer, x + 24.0F, y + 207.0F, 251.0F, 44.0F, "Ghost", DashboardIcon.GHOST, this.modalGhost);
      this.renderTypeChoice(renderer, x + 285.0F, y + 207.0F, 251.0F, 44.0F, "Rage", DashboardIcon.DANGER, !this.modalGhost);
      this.painter(renderer).text(FontAsset.INTER, "Description (optional)", x + 24.0F, y + 269.0F, 12.0F, -1711276033);
      float descriptionTarget = this.textFocus == TextInputFocus.MODAL_DESCRIPTION ? 1.0F : 0.0F;
      float descriptionFocus = this.animations
         .tween(UiId.ROOT.child("modal/description"), "focus", descriptionTarget, descriptionTarget, TransitionSpec.DURATION_140_MS);
      this.painter(renderer)
         .panel(x + 24.0F, y + 291.0F, 512.0F, 76.0F, 8.0F, 234881023, 1.0F, DashboardColors.interpolate(-14408668, 1509949439, descriptionFocus));
      this.painter(renderer)
         .text(
            FontAsset.INTER,
            this.modalDescription.isEmpty() ? "What is this config for?" : this.modalDescription,
            x + 36.0F,
            y + 302.0F,
            13.0F,
            this.modalDescription.isEmpty() ? DashboardColors.interpolate(1308622847, 872415231, descriptionFocus) : -1
         );
      this.drawRule(renderer, x, y + 387.0F, 560.0F, 1.0F, -14408668);
      if (publishing) {
         this.painter(renderer).text(FontAsset.INTER, "Your friends list isn't shared", x + 24.0F, y + 414.0F, 12.0F, -2130706433);
      }

      this.painter(renderer).panel(x + 359.0F, y + 404.0F, 79.0F, 35.0F, 8.0F, 150994943, 1.0F, -14408668);
      new DashboardWidgetRenderer(this.painter(renderer)).centeredText(FontAsset.INTER, "Cancel", x + 398.5F, y + 414.0F, 13.0F, -1275068417);
      this.painter(renderer).roundedRect(x + 450.0F, y + 404.0F, 86.0F, 35.0F, 8.0F, -335544321);

      String action = switch (this.modalMode) {
         case NEW -> "Create";
         case EDIT -> "Save";
         case COPY -> "Add";
         case PUBLISH -> "Publish";
         case UPDATE -> "Update";
      };
      new DashboardWidgetRenderer(this.painter(renderer)).centeredText(FontAsset.INTER_SEMI_BOLD, action, x + 493.0F, y + 414.0F, 13.0F, -15987700);
      this.animationScale = 1.0F;
      this.layerOpacity = 1.0F;
      this.localOffsetY = 0.0F;
   }

   private void renderTypeChoice(UiRenderer renderer, float x, float y, float width, float height, String label, DashboardIcon icon, boolean selected) {
      float target = selected ? 1.0F : 0.0F;
      float selection = this.animations.tween(UiId.ROOT.child("choice/" + label), "selection", target, target, TransitionSpec.DURATION_180_MS);
      this.painter(renderer)
         .panel(
            x,
            y,
            width,
            height,
            8.0F,
            DashboardColors.interpolate(234881023, -1250068, selection),
            1.0F,
            DashboardColors.interpolate(-14408668, -1250068, selection)
         );
      this.painter(renderer).icon(icon, x + 16.0F, y + 15.0F, 14.0F, 14.0F, 1.0F, DashboardColors.interpolate(-1, -15987700, selection));
      this.painter(renderer).text(FontAsset.INTER, label, x + 42.0F, y + 14.5F, 13.0F, DashboardColors.interpolate(-1275068417, -15987700, selection));
   }

   private boolean rawContainsPointer(float x, float y, float width, float height) {
      return this.mouseX >= x && this.mouseX <= x + width && this.mouseY >= y && this.mouseY <= y + height;
   }

   private void drawShadow(UiRenderer renderer, float x, float y, float width, float height, float radius, float blur, int color) {
      renderer.drawShadow(
         this.renderX(x),
         this.renderY(y),
         this.renderSize(width),
         this.renderSize(height),
         this.renderSize(radius),
         this.renderSize(blur),
         DashboardColors.multiplyAlpha(color, Math.max(0.0F, Math.min(1.0F, this.openingOpacity * this.layerOpacity)))
      );
   }

   private Module settingsFeature() {
      return this.page == DashboardPage.OVERLAYS ? this.selectedOverlay : this.selectedFeature;
   }

   private UiId settingId(Setting setting) {
      Module Module = this.settingsFeature();
      return UiId.ROOT.child("setting").child(NameRegistry.id(Module)).child(Module.settings.indexOf(setting));
   }

   private List<CharSequence> choiceOptions() {
      List<CharSequence> result = new ArrayList<>();
      if (this.openChoice != null) {
         result.addAll(this.openChoice.getOptions());
      }

      return result;
   }

   private PanelBounds choicePopupLayout() {
      List<CharSequence> options = this.choiceOptions();
      float width = Math.max(this.choiceAnchor.width(), this.minimumChoiceWidth);
      UiRect anchor = new UiRect(this.choiceAnchor.x() + this.choiceAnchor.width() - width, this.choiceAnchor.y(), width, this.choiceAnchor.height());
      UiRect popup = LayoutMath.placePopup(anchor, width, Math.min(220, options.size() * 26 + 6), new UiRect(330.0F, 110.0F, 1560.0F, 930.0F), 4.0F);
      return new PanelBounds(this.choiceAnchor, popup);
   }

   private void layoutSettings() {
      this.settingRows.clear();
      this.settingSections.clear();
      if (this.settingsFeature() != null) {
         int column = 0;
         float y = this.settingColumnTop(0);

         label61:
         for (SettingSection section : this.collectSettingSections()) {
            int settingIndex = 0;

            while (settingIndex < section.settings().size()) {
               boolean atColumnTop = y <= this.settingColumnTop(column) + 0.01F;
               if (!atColumnTop && y + this.remainingSectionHeight(section, settingIndex) > 1040.0F && column < SETTING_COLUMN_X.length - 1) {
                  y = this.settingColumnTop(++column);
               } else {
                  float rowY = y + 40.0F;
                  int count = 0;

                  while (true) {
                     if (settingIndex < section.settings().size()) {
                        Setting setting = section.settings().get(settingIndex);
                        float height = this.settingHeight(setting);
                        if (count <= 0 || !(rowY + height > 1040.0F)) {
                           this.settingRows.add(new SettingRow(setting, SETTING_COLUMN_X[column] + 12.0F, rowY, height, column));
                           rowY += height;
                           settingIndex++;
                           count++;
                           continue;
                        }
                     }

                     this.settingSections.add(new SettingSectionLayout(section.title(), column, y, rowY - y));
                     y = rowY + 40.0F;
                     if (settingIndex >= section.settings().size()) {
                        continue label61;
                     }

                     if (column >= SETTING_COLUMN_X.length - 1) {
                        return;
                     }

                     y = this.settingColumnTop(++column);
                     break;
                  }
               }
            }
         }

         this.markContinuedSettingSections();
      }
   }

   private List<SettingSection> collectSettingSections() {
      List<SettingSection> result = new ArrayList<>();

      for (Setting setting : this.settingsFeature().settings) {
         if (setting.isVisible()) {
            CharSequence group = setting.getTooltip();
            CharSequence title = (CharSequence)(group.isEmpty() ? "Settings" : group);
            SettingSection destination = null;

            for (SettingSection section : result) {
               if (Concat.contentEquals(section.title(), title)) {
                  destination = section;
               }
            }

            if (destination == null) {
               destination = new SettingSection(title, new ArrayList<>());
               result.add(destination);
            }

            destination.settings().add(setting);
         }
      }

      return result;
   }

   private float settingColumnTop(int column) {
      if (this.page == DashboardPage.OVERLAYS) {
         return 452.0F;
      } else if (this.selectedFeature != null && !this.selectedFeature.isKeybindable()) {
         return 110.0F;
      } else {
         return column == 0 ? 286.0F : 110.0F;
      }
   }

   private float remainingSectionHeight(SettingSection section, int first) {
      float height = 40.0F;

      for (int index = first; index < section.settings().size(); index++) {
         height += this.settingHeight(section.settings().get(index));
      }

      return height;
   }

   private float settingHeight(Setting setting) {
      if (setting instanceof FloatSetting || setting instanceof IntSetting) {
         return 56.0F;
      } else if (setting instanceof FloatRangeSetting) {
         return 56.0F;
      } else if (setting instanceof ColorSetting) {
         return 46.0F;
      } else if (setting instanceof RegistryListSetting) {
         return 46.0F;
      } else if (setting instanceof TextSetting) {
         return 76.0F;
      } else if (setting instanceof HotbarSlotsSetting) {
         return 78.0F;
      } else if (setting instanceof NamedRangeGroupSetting ranges) {
         return 32.0F + this.namedRangesHeight(ranges) + 8.0F;
      } else if (setting instanceof MultiChoiceSetting choices) {
         float header = choices.isSelectionMode() ? 76.0F : 33.0F;
         int count = choices.isSelectionMode() ? choices.getOptions().size() : this.filteredMultiChoices(choices).size();
         return header + Math.max(1, Math.min(6, count)) * 32.0F + 10.0F;
      } else {
         return setting instanceof CustomWidgetSetting custom ? custom.getHeight() + 12.0F : 39.0F;
      }
   }

   private float namedRangesHeight(NamedRangeGroupSetting setting) {
      float height = setting.getRanges().size() * 36.0F;
      return this.editedNamedRange != null && setting.getRanges().indexOf(this.editedNamedRange) >= 0 ? height + 72.0F : height;
   }

   private List<Entry<CharSequence, Boolean>> filteredMultiChoices(MultiChoiceSetting setting) {
      List<Entry<CharSequence, Boolean>> result = new ArrayList<>(setting.getOptions().entrySet());
      if (!setting.isSelectionMode()) {
         return result;
      } else {
         String query = this.multiChoiceSearches.getOrDefault(this.settingId(setting), "").toLowerCase(Locale.ROOT);
         if (!query.isEmpty()) {
            result.removeIf(entry -> !Concat.containsLowercase(entry.getKey(), query));
         }

         return result;
      }
   }

   private void markContinuedSettingSections() {
      for (int index = 0; index < this.settingSections.size(); index++) {
         SettingSectionLayout section = this.settingSections.get(index);
         boolean duplicate = false;

         for (SettingSectionLayout other : this.settingSections) {
            if (other != section && Concat.contentEquals(other.title(), section.title())) {
               duplicate = true;
            }
         }

         if (duplicate) {
            this.settingSections
               .set(index, new SettingSectionLayout(Concat.sequences(section.title(), " ·"), section.column(), section.top(), section.height()));
         }
      }
   }

   private void renderSettingsRows(UiRenderer renderer) {
      if (this.settingSections.isEmpty()) {
         float y = this.settingColumnTop(1);
         new DashboardWidgetRenderer(this.painter(renderer)).section(SETTING_COLUMN_X[1], y, 500.0F, 130.0F, 36.0F, "Settings");
         this.painter(renderer).text(FontAsset.INTER, "This Module has no settings.", SETTING_COLUMN_X[1] + 12.0F, y + 48.0F, 13.0F, -2130706433);
      } else {
         for (SettingSectionLayout section : this.settingSections) {
            new DashboardWidgetRenderer(this.painter(renderer))
               .section(SETTING_COLUMN_X[section.column()], section.top(), 500.0F, section.height(), 36.0F, section.title());
         }

         for (SettingRow row : this.settingRows) {
            this.renderSettingRow(renderer, row);
         }

         this.renderColorPickerIfPresent(renderer);
         this.renderRegistryPickerIfPresent(renderer);
      }
   }

   private void renderSettingRow(UiRenderer renderer, SettingRow row) {
      Setting setting = row.setting();
      UiId id = this.settingId(setting);
      float x = row.x();
      float y = row.y();
      CharSequence label = setting.getLabel();
      if (setting instanceof BooleanSetting toggle) {
         this.painter(renderer).text(FontAsset.INTER, label, x, y + 8.0F, 13.0F, -1);
         this.renderToggle(renderer, id, x + 446.0F, y + 6.0F, 30.0F, 19.0F, 9.0F, toggle.getValue());
      } else if (setting instanceof FloatSetting number) {
         this.renderScalarSetting(renderer, id, label, x, y, normalizedValue(number.getValue(), number.getMinimum(), number.getMaximum()), setting);
      } else if (setting instanceof IntSetting number) {
         this.renderScalarSetting(renderer, id, label, x, y, normalizedValue(number.getValue(), number.getMinimum(), number.getMaximum()), setting);
      } else if (setting instanceof FloatRangeSetting range) {
         this.renderRangeSetting(renderer, id, label, x, y, range);
      } else if (setting instanceof ChoiceSetting choice) {
         this.painter(renderer).text(FontAsset.INTER, label, x, y + 8.0F, 13.0F, -1);
         CharSequence selected = choice.getValue();
         float width = Math.max(42.0F, this.painter(renderer).textWidth(FontAsset.INTER, selected, 13.0F) + 33.0F);
         float left = x + 476.0F - width;
         this.renderChoicePill(renderer, left, y + 2.0F, width, 27.0F, selected, choice, !this.overlapsOtherChoicePopup(choice, left, y + 2.0F, width, 27.0F));
      } else if (setting instanceof MultiChoiceSetting choices) {
         this.renderMultiChoiceSetting(renderer, id, label, x, y, choices);
      } else if (setting instanceof ColorSetting color) {
         this.renderColorSetting(renderer, id, label, x, y, color);
      } else if (setting instanceof RegistryListSetting registry) {
         this.renderRegistrySetting(renderer, id, label, x, y, registry);
      } else if (setting instanceof KeybindSetting key) {
         this.painter(renderer).text(FontAsset.INTER, label, x, y + 8.0F, 13.0F, -1);
         String keyLabel = this.settingKeyLabel(key);
         float width = Math.max(36.0F, this.painter(renderer).textWidth(FontAsset.INTER, this.settingKeyLabel(key), 13.0F) + 16.0F);
         this.renderBindPill(renderer, x + 476.0F - width, y + 2.0F, width, 27.0F, keyLabel);
      } else if (setting instanceof TextSetting text) {
         this.renderTextSetting(renderer, label, x, y, text);
      } else if (setting instanceof CustomWidgetSetting custom) {
         this.renderCustomSetting(renderer, custom, x, y);
      } else if (setting instanceof HotbarSlotsSetting slots) {
         this.painter(renderer).text(FontAsset.INTER, label, x, y + 8.0F, 13.0F, -1);

         for (int slot = 0; slot < 9; slot++) {
            boolean selected = slots.isSelected(slot);
            float left = x + slot * 53;
            this.painter(renderer).panel(left, y + 32.0F, 46.0F, 32.0F, 6.0F, selected ? 268435455 : 234881023, 1.0F, selected ? 1728053247 : -14408668);
            new DashboardWidgetRenderer(this.painter(renderer))
               .centeredText(FontAsset.INTER, Integer.toString(slot + 1), left + 23.0F, y + 40.0F, 13.0F, selected ? -1 : -2130706433);
         }
      } else if (setting instanceof NamedRangeGroupSetting ranges) {
         this.renderNamedRanges(renderer, ranges, id, x, y);
      } else {
         this.painter(renderer).text(FontAsset.INTER, label, x, y + 8.0F, 13.0F, -1);
         CharSequence unit = setting.getUnit();
         new DashboardWidgetRenderer(this.painter(renderer))
            .rightAlignedText(FontAsset.INTER, (CharSequence)(unit.isEmpty() ? "Not editable here" : unit), x + 476.0F, y + 9.0F, 12.0F, -2130706433);
      }
   }

   private static float normalizedValue(float value, float minimum, float maximum) {
      float range = maximum - minimum;
      return range <= 0.0F ? 0.0F : Math.max(0.0F, Math.min(1.0F, (value - minimum) / range));
   }

   private static String formatSettingFloat(float value) {
      return value == Math.round(value) ? Integer.toString(Math.round(value)) : String.format(Locale.ROOT, "%.2f", value);
   }

   private boolean editingNumber(Setting setting) {
      return this.textFocus == TextInputFocus.SETTING_NUMBER && this.numericSetting == setting;
   }

   private boolean editingRange(FloatRangeSetting setting, boolean upper) {
      return this.editingNumber(setting) && this.editingUpperRange == upper;
   }

   private String rangeValueText(FloatRangeSetting setting, boolean upper) {
      return this.editingRange(setting, upper) ? this.numericText : formatSettingFloat(upper ? setting.getUpper() : setting.getLower());
   }

   private CharSequence scalarValueText(Setting setting) {
      if (this.editingNumber(setting)) {
         return Concat.sequences(this.numericText, setting.getUnit());
      } else if (setting instanceof FloatSetting number) {
         CharSequence override = number.getDisplayOverride();
         return (CharSequence)(override != null ? override : Concat.sequences(formatSettingFloat(number.getValue()), number.getUnit()));
      } else {
         IntSetting number = (IntSetting)setting;
         return Concat.sequences(Integer.toString(number.getValue()), number.getUnit());
      }
   }

   private void renderScalarSetting(UiRenderer renderer, UiId id, CharSequence label, float x, float y, float value, Setting setting) {
      boolean editing = this.editingNumber(setting);
      this.painter(renderer).text(FontAsset.INTER, label, x, y + 8.0F, 13.0F, -1);
      new DashboardWidgetRenderer(this.painter(renderer))
         .rightAlignedText(FontAsset.INTER, this.scalarValueText(setting), x + 476.0F, y + 9.0F, 12.0F, editing ? -1 : -2130706433);
      if (editing && caretVisible()) {
         float unitWidth = this.painter(renderer).textWidth(FontAsset.INTER, setting.getUnit(), 12.0F);
         this.painter(renderer).roundedRect(x + 476.0F - unitWidth - 1.0F, y + 9.0F, 1.0F, 14.0F, 0.0F, -1275068417);
      }

      this.renderSlider(renderer, id, x, y + 33.0F, 476.0F, 7.0F, value);
   }

   private void renderSlider(UiRenderer renderer, UiId id, float x, float y, float width, float height, float value) {
      float visual = this.animations.spring(id, "visual-value", value, value, SpringSpec.CRITICAL_10_HZ);
      visual = Math.max(0.0F, Math.min(1.0F, visual));
      this.painter(renderer).roundedRect(x, y, width, height, 3.5F, 536870911);
      float thumb = DashboardLayout.sliderThumbCenter(x, width, 16.0F, visual);
      this.painter(renderer).roundedRect(x, y, thumb - x, height, 3.5F, -4144960);
      this.painter(renderer).roundedRect(thumb - 8.0F, y - 1.0F, 16.0F, 9.0F, 2.0F, -4144960);
   }

   private float[] rangeTextGeometry(FloatRangeSetting setting, float x) {
      UiRenderer renderer = KothCombatClient.uiRenderer;
      float lower = Math.max(
         this.editingRange(setting, false) ? 10.0F : 0.0F, this.painter(renderer).textWidth(FontAsset.INTER, this.rangeValueText(setting, false), 12.0F)
      );
      float upper = Math.max(
         this.editingRange(setting, true) ? 10.0F : 0.0F, this.painter(renderer).textWidth(FontAsset.INTER, this.rangeValueText(setting, true), 12.0F)
      );
      float separator = this.painter(renderer).textWidth(FontAsset.INTER, RANGE_VALUE_SEPARATOR, 12.0F);
      float unit = this.painter(renderer).textWidth(FontAsset.INTER, setting.getUnit(), 12.0F);
      float start = x + 476.0F - (lower + separator + upper + unit);
      return new float[]{start, start + lower, start + lower + separator, start + lower + separator + upper, lower, upper};
   }

   private void renderRangeSetting(UiRenderer renderer, UiId id, CharSequence label, float x, float y, FloatRangeSetting range) {
      this.painter(renderer).text(FontAsset.INTER, label, x, y + 8.0F, 13.0F, -1);
      boolean lowerEditing = this.editingRange(range, false);
      boolean upperEditing = this.editingRange(range, true);
      float[] positions = this.rangeTextGeometry(range, x);
      this.painter(renderer).text(FontAsset.INTER, this.rangeValueText(range, false), positions[0], y + 9.0F, 12.0F, lowerEditing ? -1 : -2130706433);
      this.painter(renderer).text(FontAsset.INTER, RANGE_VALUE_SEPARATOR, positions[1], y + 9.0F, 12.0F, -2130706433);
      this.painter(renderer).text(FontAsset.INTER, this.rangeValueText(range, true), positions[2], y + 9.0F, 12.0F, upperEditing ? -1 : -2130706433);
      this.painter(renderer).text(FontAsset.INTER, range.getUnit(), positions[3], y + 9.0F, 12.0F, -2130706433);
      if ((lowerEditing || upperEditing) && caretVisible()) {
         this.painter(renderer).roundedRect((lowerEditing ? positions[1] : positions[3]) - 1.0F, y + 9.0F, 1.0F, 14.0F, 0.0F, -1275068417);
      }

      float lower = normalizedValue(range.getLower(), range.getMinimum(), range.getMaximum());
      float upper = normalizedValue(range.getUpper(), range.getMinimum(), range.getMaximum());
      this.renderRangeSlider(renderer, id, x, y + 33.0F, 476.0F, 7.0F, lower, upper);
   }

   private void renderRangeSlider(UiRenderer renderer, UiId id, float x, float y, float width, float height, float lower, float upper) {
      float visualLower = DashboardLayout.clampFraction(this.animations.spring(id, "visual-min", lower, lower, SpringSpec.CRITICAL_10_HZ));
      float visualUpper = DashboardLayout.clampFraction(this.animations.spring(id, "visual-max", upper, upper, SpringSpec.CRITICAL_10_HZ));
      this.painter(renderer).roundedRect(x, y, width, height, 3.5F, 536870911);
      float left = DashboardLayout.sliderThumbCenter(x, width, 16.0F, visualLower);
      float right = DashboardLayout.sliderThumbCenter(x, width, 16.0F, Math.max(visualLower, visualUpper));
      this.painter(renderer).roundedRect(left, y, Math.max(0.0F, right - left), height, 3.5F, -4144960);
      this.painter(renderer).roundedRect(left - 8.0F, y - 1.0F, 16.0F, 9.0F, 2.0F, -4144960);
      this.painter(renderer).roundedRect(right - 8.0F, y - 1.0F, 16.0F, 9.0F, 2.0F, -4144960);
   }

   private String settingKeyLabel(KeybindSetting setting) {
      return this.capturingBind && this.bindingSetting == setting ? "Press a key..." : setting.getKey().displayLabel();
   }

   private void renderTextSetting(UiRenderer renderer, CharSequence label, float x, float y, TextSetting setting) {
      this.painter(renderer).text(FontAsset.INTER, label, x, y + 8.0F, 13.0F, -1);
      boolean editing = this.textFocus == TextInputFocus.SETTING_TEXT && this.textSetting == setting;
      this.painter(renderer).panel(x, y + 30.0F, 476.0F, 32.0F, 5.0F, 234881023, 1.0F, editing ? 1728053247 : -14408668);
      String text = editing ? this.settingText : setting.getText();
      String displayed = text.isEmpty() && !editing ? setting.getPlaceholder() : text;
      renderer.pushScissor(this.renderX(x), this.renderY(y + 30.0F), this.renderSize(476.0F), this.renderSize(32.0F));
      this.painter(renderer).text(FontAsset.INTER, displayed, x + 10.0F, y + 39.0F, 13.0F, text.isEmpty() && !editing ? -2130706433 : -1);
      if (editing && caretVisible()) {
         float caretX = x + 10.0F + this.painter(renderer).textWidth(FontAsset.INTER, text, 13.0F) + 2.0F;
         this.painter(renderer).roundedRect(caretX, y + 37.0F, 1.0F, 16.0F, 0.0F, -1275068417);
      }

      renderer.popScissor();
   }

   private boolean overlapsOtherChoicePopup(ChoiceSetting setting, float x, float y, float width, float height) {
      if (this.openChoice != null && this.openChoice != setting) {
         UiRect popup = this.choicePopupLayout().popup();
         return x < popup.x() + popup.width() && x + width > popup.x() && y < popup.y() + popup.height() && y + height > popup.y();
      } else {
         return false;
      }
   }

   private void renderChoicePill(UiRenderer renderer, float x, float y, float width, float height, CharSequence text, ChoiceSetting setting, boolean chevron) {
      this.painter(renderer).roundedRect(x, y, width, height, 5.0F, 268435455);
      renderer.pushScissor(this.renderX(x), this.renderY(y), this.renderSize(width), this.renderSize(height));
      this.painter(renderer).text(FontAsset.INTER, text, x + 8.0F, y + 6.0F, 13.0F, -2130706433);
      if (chevron) {
         UiId id = this.settingId(setting).child("chevron");
         float target = this.openChoice == setting ? 1.0F : 0.0F;
         float up = this.animations.tween(id, "up", target, target, TransitionSpec.DURATION_180_MS);
         float iconX = x + width - 13.0F - 3.75F;
         float iconY = y + height * 0.5F - 2.25F;
         if (up < 0.999F) {
            this.painter(renderer).icon(DashboardIcon.DROPDOWN_CHEVRON, iconX, iconY, 7.5F, 4.5F, 1.0F - up, -6710887);
         }

         if (up > 0.001F) {
            this.painter(renderer).icon(DashboardIcon.DROPDOWN_CHEVRON_UP, iconX, iconY, 7.5F, 4.5F, up, -6710887);
         }
      }

      renderer.popScissor();
   }

   private void renderMultiChoiceSetting(UiRenderer renderer, UiId id, CharSequence label, float x, float y, MultiChoiceSetting setting) {
      this.painter(renderer).text(FontAsset.INTER, label, x, y + 8.0F, 13.0F, -1);
      if (setting.isSelectionMode()) {
         this.renderSearchBox(
            renderer,
            id.child("search"),
            x,
            y + 30.0F,
            476.0F,
            this.multiChoiceSearches.getOrDefault(this.settingId(setting), ""),
            this.textFocus == TextInputFocus.MULTI_SEARCH && this.searchedMultiChoice == setting,
            "Search options"
         );
      }

      List<Entry<CharSequence, Boolean>> options = this.filteredMultiChoices(setting);
      float top = y + (setting.isSelectionMode() ? 76.0F : 33.0F);
      int visibleCount = setting.isSelectionMode() ? setting.getOptions().size() : this.filteredMultiChoices(setting).size();
      float height = Math.max(1, Math.min(6, visibleCount)) * 32.0F;
      float scroll = this.multiChoiceScroll.getOrDefault(id, 0.0F);
      float totalHeight = options.size() * 32.0F;
      boolean overflowing = totalHeight > height;
      float rowWidth = overflowing ? 466.0F : 476.0F;
      renderer.pushScissor(this.renderX(x), this.renderY(top), this.renderSize(476.0F), this.renderSize(height));

      for (int index = 0; index < options.size(); index++) {
         float rowY = top + index * 32.0F - scroll;
         if (!(rowY + 32.0F < top) && !(rowY > top + height)) {
            Entry<CharSequence, Boolean> option = options.get(index);
            this.renderOptionRow(
               renderer, id.child("option").child(option.getKey()), x, rowY, rowWidth, option.getKey(), null, Boolean.TRUE.equals(option.getValue())
            );
         }
      }

      renderer.popScissor();
      if (overflowing) {
         float thumbHeight = Math.max(24.0F, height * height / totalHeight);
         float travel = height - thumbHeight;
         float thumbY = top + travel * (scroll / (totalHeight - height));
         this.painter(renderer).roundedRect(x + 476.0F - 4.0F, top, 3.0F, height, 1.5F, 352321535);
         this.painter(renderer).roundedRect(x + 476.0F - 5.0F, thumbY, 5.0F, thumbHeight, 2.5F, 1728053247);
      }

      if (options.isEmpty()) {
         this.painter(renderer).text(FontAsset.INTER, "No options match that search.", x, top + 8.0F, 12.0F, -2130706433);
      }
   }

   private void renderSearchBox(UiRenderer renderer, UiId id, float x, float y, float width, String value, boolean focused, String placeholder) {
      float target = focused ? 1.0F : 0.0F;
      float focus = this.animations.tween(id, "focus", target, target, TransitionSpec.DURATION_140_MS);
      this.painter(renderer).panel(x, y, width, 34.0F, 6.0F, 234881023, 1.0F, DashboardColors.interpolate(-14408668, 1509949439, focus));
      this.drawGlyph(renderer, 57681, x + 12.0F, y + 9.0F, 16.0F, 1308622847);
      this.painter(renderer).text(FontAsset.INTER, value.isEmpty() ? placeholder : value, x + 36.0F, y + 9.5F, 13.0F, value.isEmpty() ? 1308622847 : -1);
      if (focused && caretVisible()) {
         float caretX = x + 36.0F + this.painter(renderer).textWidth(FontAsset.INTER, value, 13.0F);
         this.drawRule(renderer, caretX, y + 8.0F, 1.5F, 17.0F, -1);
      }
   }

   private void renderOptionRow(UiRenderer renderer, UiId id, float x, float y, float width, CharSequence label, CharSequence suffix, boolean selected) {
      float target = selected ? 1.0F : 0.0F;
      float fill = this.animations.tween(id, "fill", target, target, TransitionSpec.DURATION_140_MS);
      float indicator = this.animations.tween(id, "indicator", target, target, TransitionSpec.DURATION_160_MS);
      int color = DashboardColors.multiplyAlpha(268435455, fill);
      if (color >>> 24 != 0) {
         this.drawPixelAlignedPanel(renderer, x, y, width, 28.0F, 3.0F, color, 0.0F, 0);
      }

      if (indicator > 0.001F) {
         float height = 10.0F * indicator;
         this.painter(renderer).roundedRect(x + 8.0F, y + 14.0F - height * 0.5F, 3.0F, height, 1.5F, DashboardColors.multiplyAlpha(-4144960, indicator));
      }

      this.painter(renderer).text(FontAsset.INTER, label, x + 19.0F * fill, y + 7.0F, 13.0F, DashboardColors.interpolate(-2130706433, -1, fill));
      if (suffix != null) {
         new DashboardWidgetRenderer(this.painter(renderer)).rightAlignedText(FontAsset.INTER, suffix, x + width - 10.0F, y + 8.0F, 11.0F, -2130706433);
      }
   }

   private void renderConditionRow(UiRenderer renderer, String label, float x, float y, boolean selected) {
      this.renderConditionRow(renderer, label, x, y, 476.0F, selected);
   }

   private void renderConditionRow(UiRenderer renderer, String label, float x, float y, float width, boolean selected) {
      UiId id = UiId.ROOT.child("condition/" + label);
      float target = selected ? 1.0F : 0.0F;
      float fill = this.animations.tween(id, "fill", target, target, TransitionSpec.DURATION_140_MS);
      float indicator = this.animations.tween(id, "indicator", target, target, TransitionSpec.DURATION_160_MS);
      int color = DashboardColors.multiplyAlpha(268435455, fill);
      if (color >>> 24 != 0) {
         this.painter(renderer).roundedRect(x, y, width, 31.0F, 3.0F, color);
      }

      if (indicator > 0.001F) {
         float height = 10.0F * indicator;
         this.painter(renderer).roundedRect(x + 8.0F, y + 15.5F - height * 0.5F, 3.0F, height, 1.5F, DashboardColors.multiplyAlpha(-4144960, indicator));
      }

      this.painter(renderer).text(FontAsset.INTER, label, x + 19.0F * fill, y + 8.0F, 13.0F, DashboardColors.interpolate(-2130706433, -1, fill));
   }

   private void renderSlider(UiRenderer renderer, String id, float x, float y, float width, float height, float value) {
      this.renderSlider(renderer, UiId.ROOT.child(id), x, y, width, height, value);
   }

   private void renderRangeSlider(UiRenderer renderer, String id, float x, float y, float width, float height, float lower, float upper) {
      this.renderRangeSlider(renderer, UiId.ROOT.child(id), x, y, width, height, lower, upper);
   }

   private void drawPixelAlignedPanel(UiRenderer renderer, float x, float y, float width, float height, float radius, int fill, float borderWidth, int border) {
      float opacity = Math.max(0.0F, Math.min(1.0F, this.openingOpacity * this.layerOpacity));
      renderer.drawPixelAlignedRect(
         this.renderX(x),
         this.renderY(y),
         this.renderSize(width),
         this.renderSize(height),
         this.renderSize(radius),
         DashboardColors.multiplyAlpha(fill, opacity),
         this.renderSize(borderWidth),
         DashboardColors.multiplyAlpha(border, opacity)
      );
   }

   private void renderCustomSetting(UiRenderer renderer, CustomWidgetSetting setting, float x, float y) {
      float height = setting.getHeight();
      int pages = setting.getColumnCount();
      int selected = Math.floorMod(setting.getLayoutIndex(), pages);
      setting.setLayoutIndex(selected);
      this.painter(renderer).backdropPanel(x, y, 476.0F, height, 8.0F, -871888888, 1.0F, -14408668);
      renderer.pushScissor(this.renderX(x), this.renderY(y), this.renderSize(476.0F), this.renderSize(height));
      ItemHudLayout layout = new ItemHudLayout(
         renderer,
         this.renderX(x),
         this.renderY(y),
         this.renderSize(1.0F),
         476.0F,
         height,
         Math.max(0.0F, Math.min(1.0F, this.openingOpacity * this.layerOpacity)),
         selected,
         this.mouseX - x,
         this.mouseY - y
      );
      setting.render(layout);
      renderer.popScissor();
      if (pages > 1) {
         UiId id = this.settingId(setting);
         new DashboardWidgetRenderer(this.painter(renderer))
            .centeredText(FontAsset.INTER, selected + 1 + "/" + pages, x + 238.0F, y + 12.0F, 11.0F, -2130706433);
         this.renderPreviewArrow(renderer, id.child("prev"), previewArrowBounds(x, y, height, false), true);
         this.renderPreviewArrow(renderer, id.child("next"), previewArrowBounds(x, y, height, true), false);
      }
   }

   private static UiRect previewArrowBounds(float x, float y, float height, boolean next) {
      return new UiRect(next ? x + 476.0F - 10.0F - 26.0F : x + 10.0F, y + (height - 26.0F) * 0.5F, 26.0F, 26.0F);
   }

   private void renderPreviewArrow(UiRenderer renderer, UiId id, UiRect bounds, boolean previous) {
      float target = this.containsPointer(bounds.x(), bounds.y(), bounds.width(), bounds.height()) ? 1.0F : 0.0F;
      float hover = this.animations.tween(id, "hover", target, target, TransitionSpec.DURATION_140_MS);
      this.painter(renderer)
         .panel(
            bounds.x(),
            bounds.y(),
            bounds.width(),
            bounds.height(),
            6.0F,
            DashboardColors.interpolate(184549375, 352321535, hover),
            1.0F,
            DashboardColors.interpolate(352321535, 1090519039, hover)
         );
      this.painter(renderer)
         .icon(
            previous ? DashboardIcon.PREVIEW_PREV : DashboardIcon.PREVIEW_NEXT,
            bounds.x() + 6.5F,
            bounds.y() + 6.5F,
            13.0F,
            13.0F,
            1.0F,
            DashboardColors.interpolate(-2130706433, -1, hover)
         );
   }

   private void renderColorSetting(UiRenderer renderer, UiId id, CharSequence label, float x, float y, ColorSetting setting) {
      int color = setting.getArgb();
      float target = this.openColorPicker == setting ? 1.0F : 0.0F;
      float selected = this.animations.tween(id, "selection", target, target, TransitionSpec.DURATION_140_MS);
      this.painter(renderer).text(FontAsset.INTER, label, x, y + 8.0F, 13.0F, -1);
      this.painter(renderer)
         .panel(
            x + 412.0F,
            y,
            64.0F,
            31.0F,
            6.0F,
            DashboardColors.interpolate(234881023, 352321535, selected),
            1.0F,
            DashboardColors.interpolate(-14408668, 1728053247, selected)
         );
      this.painter(renderer).roundedRect(x + 420.0F, y + 7.0F, 17.0F, 17.0F, 4.0F, color);
      this.painter(renderer).text(FontAsset.INTER, "Edit", x + 444.0F, y + 8.0F, 11.0F, DashboardColors.interpolate(-2130706433, -1275068417, selected));
   }

   private void renderRegistrySetting(UiRenderer renderer, UiId id, CharSequence label, float x, float y, RegistryListSetting setting) {
      float target = this.openRegistryPicker == setting ? 1.0F : 0.0F;
      float selected = this.animations.tween(id, "selection", target, target, TransitionSpec.DURATION_140_MS);
      int count = setting.getSelectedCount();
      this.painter(renderer).text(FontAsset.INTER, label, x, y + 8.0F, 13.0F, -1);
      this.painter(renderer)
         .panel(
            x + 412.0F,
            y,
            64.0F,
            31.0F,
            6.0F,
            DashboardColors.interpolate(234881023, 352321535, selected),
            1.0F,
            DashboardColors.interpolate(-14408668, 1728053247, selected)
         );
      new DashboardWidgetRenderer(this.painter(renderer))
         .centeredText(FontAsset.INTER, "Edit", x + 444.0F, y + 9.0F, 11.0F, DashboardColors.interpolate(-2130706433, -1275068417, selected));
      String summary = count == 0 ? "Any" : count + " selected";
      new DashboardWidgetRenderer(this.painter(renderer)).rightAlignedText(FontAsset.INTER, summary, x + 400.0F, y + 9.0F, 12.0F, -2130706433);
   }

   private int unusedSettingColumn() {
      for (int column = SETTING_COLUMN_X.length - 1; column >= 0; column--) {
         boolean occupied = false;

         for (SettingSectionLayout section : this.settingSections) {
            if (section.column() == column) {
               occupied = true;
            }
         }

         if (!occupied) {
            return column;
         }
      }

      return -1;
   }

   private List<ColorSetting> visibleColorSettings() {
      List<ColorSetting> result = new ArrayList<>();
      Module Module = this.settingsFeature();
      if (Module == null) {
         return result;
      } else {
         for (Setting setting : Module.settings) {
            if (setting instanceof ColorSetting color && setting.isVisible()) {
               result.add(color);
            }
         }

         return result;
      }
   }

   private List<RegistryListSetting<?>> visibleRegistrySettings() {
      List<RegistryListSetting<?>> result = new ArrayList<>();
      Module Module = this.settingsFeature();
      if (Module == null) {
         return result;
      } else {
         for (Setting setting : Module.settings) {
            if (setting instanceof RegistryListSetting<?> registry && setting.isVisible()) {
               result.add(registry);
            }
         }

         return result;
      }
   }

   private void renderColorPickerIfPresent(UiRenderer renderer) {
      if (this.openColorPicker != null && this.unusedSettingColumn() >= 0) {
         this.renderColorPicker(renderer);
      }
   }

   private void renderColorPicker(UiRenderer renderer) {
      int column = this.unusedSettingColumn();
      float panelX = SETTING_COLUMN_X[column];
      float x = panelX + 12.0F;
      float top = this.settingColumnTop(column);
      int color = this.openColorPicker.getArgb();
      float hue = DashboardColorPicker.hue(color);
      float saturation = DashboardColorPicker.saturation(color);
      float brightness = DashboardColors.brightness(color);
      float alpha = (color >>> 24 & 0xFF) / 255.0F;
      List<ColorSetting> settings = this.visibleColorSettings();
      float squareY = DashboardLayout.optionGridBottom(top, settings.size());
      new DashboardWidgetRenderer(this.painter(renderer)).section(panelX, top, 500.0F, squareY - top + 373.0F, 36.0F, "Color");

      for (int index = 0; index < settings.size(); index++) {
         ColorSetting setting = settings.get(index);
         this.renderColorTarget(renderer, x + index % 2 * 244, top + 48.0F + index / 2 * 44, 232.0F, setting.getLabel(), setting, setting.getArgb());
      }

      float opacity = Math.max(0.0F, Math.min(1.0F, this.openingOpacity * this.layerOpacity));
      renderer.drawSaturationBrightness(
         this.renderX(x), this.renderY(squareY), this.renderSize(476.0F), this.renderSize(190.0F), this.renderSize(5.0F), hue, opacity
      );
      float handleX = x + saturation * 476.0F;
      float handleY = squareY + (1.0F - brightness) * 190.0F;
      this.drawShadow(renderer, handleX - 5.0F, handleY - 5.0F, 10.0F, 10.0F, 5.0F, 4.0F, Integer.MIN_VALUE);
      this.painter(renderer).panel(handleX - 5.0F, handleY - 5.0F, 10.0F, 10.0F, 5.0F, 0, 2.0F, -1);
      float stripsY = squareY + 204.0F;
      this.painter(renderer).panel(x, stripsY, 24.0F, 24.0F, 5.0F, color, 1.0F, 872415231);
      renderer.drawHueStrip(
         this.renderX(x + 36.0F), this.renderY(stripsY + 2.0F), this.renderSize(440.0F), this.renderSize(7.0F), this.renderSize(3.5F), opacity
      );
      renderer.drawAlphaStrip(
         this.renderX(x + 36.0F),
         this.renderY(stripsY + 17.0F),
         this.renderSize(440.0F),
         this.renderSize(7.0F),
         this.renderSize(3.5F),
         (color >> 16 & 0xFF) / 255.0F,
         (color >> 8 & 0xFF) / 255.0F,
         (color & 0xFF) / 255.0F,
         opacity
      );
      float hueX = DashboardLayout.sliderThumbCenter(x + 36.0F, 440.0F, 9.0F, hue);
      float alphaX = DashboardLayout.sliderThumbCenter(x + 36.0F, 440.0F, 9.0F, alpha);
      this.drawShadow(renderer, hueX - 4.5F, stripsY - 2.5F, 9.0F, 16.0F, 4.5F, 3.0F, 1711276032);
      this.painter(renderer).panel(hueX - 4.5F, stripsY - 2.5F, 9.0F, 16.0F, 4.5F, 0, 2.0F, -1);
      this.drawShadow(renderer, alphaX - 4.5F, stripsY + 12.5F, 9.0F, 16.0F, 4.5F, 3.0F, 1711276032);
      this.painter(renderer).panel(alphaX - 4.5F, stripsY + 12.5F, 9.0F, 16.0F, 4.5F, 0, 2.0F, -1);
      this.painter(renderer).panel(x, squareY + 247.0F, 476.0F, 38.0F, 6.0F, -15921907, 1.0F, -14671840);
      String hex = String.format(Locale.ROOT, "#%02X%02X%02X", color >> 16 & 0xFF, color >> 8 & 0xFF, color & 0xFF);
      this.painter(renderer).text(FontAsset.JETBRAINS_MONO, hex, x + 12.0F, squareY + 258.0F, 13.0F, -1275068417);
      this.drawRule(renderer, x + 402.0F, squareY + 255.0F, 1.0F, 22.0F, -14671840);
      new DashboardWidgetRenderer(this.painter(renderer))
         .rightAlignedText(FontAsset.INTER, Math.round(alpha * 100.0F) + "%", x + 464.0F, squareY + 258.5F, 13.0F, -1711276033);
      this.drawRule(renderer, panelX, squareY + 301.0F, 500.0F, 1.0F, -14671840);
      this.painter(renderer).text(FontAsset.INTER_SEMI_BOLD, "PRESETS", x, squareY + 315.0F, 10.0F, -2130706433);

      for (int index = 0; index < COLOR_PRESETS.length; index++) {
         this.painter(renderer).panel(x + index * 30, squareY + 339.0F, 18.0F, 18.0F, 5.0F, COLOR_PRESETS[index], 1.0F, 872415231);
      }
   }

   private void renderColorTarget(UiRenderer renderer, float x, float y, float width, CharSequence label, ColorSetting setting, int color) {
      float target = this.openColorPicker == setting ? 1.0F : 0.0F;
      float selected = this.animations.tween(this.settingId(setting).child("color-target"), "selection", target, target, TransitionSpec.DURATION_180_MS);
      this.painter(renderer)
         .panel(
            x,
            y,
            width,
            32.0F,
            6.0F,
            DashboardColors.interpolate(234881023, 268435455, selected),
            1.0F,
            DashboardColors.interpolate(-14408668, 1728053247, selected)
         );
      this.painter(renderer).panel(x + 9.0F, y + 8.0F, 16.0F, 16.0F, 4.0F, color, 1.0F, 872415231);
      this.painter(renderer).text(FontAsset.INTER, label, x + 34.0F, y + 8.0F, 13.0F, DashboardColors.interpolate(-1711276033, -1, selected));
   }

   private void renderRegistryPickerIfPresent(UiRenderer renderer) {
      if (this.openRegistryPicker != null && this.unusedSettingColumn() >= 0) {
         this.renderRegistryPicker(renderer);
      }
   }

   private <T> void refreshRegistryRows(RegistryListSetting<T> setting) {
      String key = System.identityHashCode(setting) + "/" + this.registrySearch + "/" + setting.getSelectedIds().hashCode();
      if (!key.equals(this.registryCacheKey)) {
         this.registryCacheKey = key;
         Registry<T> registry = setting.getRegistry();
         Predicate<T> filter = setting.getEntryFilter();
         Function<T, String> labelProvider = setting.getEntryLabel();
         String query = this.registrySearch.toLowerCase(Locale.ROOT);
         this.registryRows.clear();

         for (T entry : registry) {
            if (filter.test(entry)) {
               RegistryKey<T> registryKey = (RegistryKey<T>)registry.getKey(entry).orElse(null);
               if (registryKey != null) {
                  String label = labelProvider.apply(entry);
                  if (query.isEmpty() || label.toLowerCase(Locale.ROOT).contains(query) || registryKey.getValue().toString().contains(query)) {
                     this.registryRows.add(new RegistryPickerRow(registryKey.getValue(), label));
                  }
               }
            }
         }

         this.registryRows.sort(Comparator.comparing(RegistryPickerRow::label));
         this.registryGroupStates.clear();

         for (RegistryEntryGroup<T> group : setting.getGroups()) {
            this.registryGroupStates.add(setting.getGroupState(group));
         }
      }
   }

   private float layoutRegistryGroups(UiRenderer renderer, RegistryListSetting<?> setting, List<UiRect> bounds, float x, float y) {
      float offset = 0.0F;
      float row = 0.0F;
      List<? extends RegistryEntryGroup<?>> groups = setting.getGroups();

      for (int index = 0; index < groups.size(); index++) {
         CharSequence label = groups.get(index).label();
         float width = this.painter(renderer).textWidth(FontAsset.INTER, label, 12.0F) + 26.0F;
         if (offset > 0.0F && offset + width > 476.0F) {
            offset = 0.0F;
            row++;
         }

         if (bounds != null) {
            bounds.add(new UiRect(x + offset, y + row * 34.0F, width, 26.0F));
         }

         offset += width + 8.0F;
      }

      return (row + 1.0F) * 34.0F;
   }

   private float registryListTop(UiRenderer renderer, RegistryListSetting<?> setting, float top) {
      return setting.getGroups().isEmpty() ? top + 114.0F : top + 118.0F + this.layoutRegistryGroups(renderer, setting, null, 0.0F, 0.0F) + 20.0F;
   }

   private void renderRegistryPicker(UiRenderer renderer) {
      RegistryListSetting<?> setting = this.openRegistryPicker;
      this.refreshRegistryRows(setting);
      int column = this.unusedSettingColumn();
      float panelX = SETTING_COLUMN_X[column];
      float x = panelX + 12.0F;
      float top = this.settingColumnTop(column);
      float listTop = this.registryListTop(renderer, setting, top);
      float height = listTop - top + 300.0F + 56.0F;
      new DashboardWidgetRenderer(this.painter(renderer)).section(panelX, top, 500.0F, height, 36.0F, setting.getLabel());
      this.renderSearchBox(
         renderer,
         UiId.ROOT.child("picker/search"),
         x,
         top + 48.0F,
         476.0F,
         this.registrySearch,
         this.textFocus == TextInputFocus.PICKER_SEARCH,
         "Search entries"
      );
      if (!setting.getGroups().isEmpty()) {
         this.painter(renderer).text(FontAsset.INTER_SEMI_BOLD, "GROUPS", x, top + 96.0F, 10.0F, -2130706433);
         List<UiRect> bounds = new ArrayList<>();
         this.layoutRegistryGroups(renderer, setting, bounds, x, top + 114.0F);
         List<? extends RegistryEntryGroup<?>> groups = setting.getGroups();

         for (int index = 0; index < bounds.size() && index < this.registryGroupStates.size(); index++) {
            this.renderRegistryGroup(renderer, bounds.get(index), groups.get(index).label(), this.registryGroupStates.get(index));
         }
      }

      this.drawRule(renderer, panelX, listTop - 12.0F, 500.0F, 1.0F, -14671840);
      if (this.registryRows.isEmpty()) {
         this.painter(renderer).text(FontAsset.INTER, "No entries match that search.", x, listTop + 8.0F, 13.0F, -2130706433);
      }

      renderer.pushScissor(this.renderX(x), this.renderY(listTop), this.renderSize(476.0F), this.renderSize(300.0F));

      for (int index = 0; index < this.registryRows.size(); index++) {
         float y = listTop + index * 32.0F - this.registryScroll;
         if (!(y + 32.0F < listTop) && !(y > listTop + 300.0F)) {
            RegistryPickerRow row = this.registryRows.get(index);
            boolean selected = setting.isIdSelected(row.id());
            this.renderOptionRow(renderer, UiId.ROOT.child("picker/entry/" + row.id()), x, y, 476.0F, row.label(), row.id().getPath(), selected);
         }
      }

      renderer.popScissor();
      float footer = listTop + 300.0F + 16.0F;
      this.drawRule(renderer, panelX, footer - 12.0F, 500.0F, 1.0F, -14671840);
      int count = setting.getSelectedCount();
      String selection = count == 0 ? "Any entry allowed" : count + " selected";
      this.painter(renderer).text(FontAsset.INTER, selection, x, footer + 8.0F, 12.0F, -2130706433);
      this.painter(renderer).panel(x + 476.0F - 64.0F, footer, 64.0F, 28.0F, 6.0F, 234881023, 1.0F, -14408668);
      new DashboardWidgetRenderer(this.painter(renderer))
         .centeredText(FontAsset.INTER, "Clear", x + 476.0F - 32.0F, footer + 8.0F, 12.0F, count == 0 ? -2130706433 : -1275068417);
   }

   private void renderRegistryGroup(UiRenderer renderer, UiRect bounds, CharSequence label, SelectionState state) {
      boolean all = state == SelectionState.ALL;
      boolean partial = state == SelectionState.PARTIAL;
      this.painter(renderer)
         .panel(bounds.x(), bounds.y(), bounds.width(), bounds.height(), 6.0F, all ? 268435455 : 234881023, 1.0F, all ? 1728053247 : -14408668);
      if (partial) {
         this.painter(renderer).roundedRect(bounds.x() + 9.0F, bounds.y() + 11.0F, 4.0F, 4.0F, 2.0F, -1275068417);
      }

      this.painter(renderer)
         .text(FontAsset.INTER, label, bounds.x() + (partial ? 19 : 13), bounds.y() + 7.0F, 12.0F, all ? -1 : (partial ? -1275068417 : -2130706433));
   }

   private void renderNamedRanges(UiRenderer renderer, NamedRangeGroupSetting setting, UiId id, float x, float y) {
      this.painter(renderer).text(FontAsset.INTER, setting.getLabel(), x, y + 8.0F, 13.0F, -1);
      List<NamedRange> ranges = setting.getRanges();
      float top = y + 32.0F;
      float right = x + 476.0F;
      NamedRange dragging = null;
      float dragY = 0.0F;
      int dragIndex = -1;

      for (int index = 0; index < ranges.size(); index++) {
         NamedRange range = ranges.get(index);
         UiId rowId = id.child(range.getLabel());
         if (this.draggedNamedRange == range) {
            float offset = this.animations.snap(rowId, "offset", this.draggedRangeY(top, ranges.size()) - top);
            dragging = range;
            dragY = top + offset;
            dragIndex = index;
         } else {
            float target = this.namedRangeOffset(setting, index);
            float offset = this.animations.spring(rowId, "offset", target, target, SpringSpec.CRITICAL_10_HZ);
            this.renderNamedRangeRow(renderer, setting, rowId, range, index, x, top + offset, right, false);
         }
      }

      if (dragging != null) {
         this.renderNamedRangeRow(renderer, setting, id.child(dragging.getLabel()), dragging, dragIndex, x, dragY, right, true);
      }
   }

   private float namedRangeOffset(NamedRangeGroupSetting setting, int index) {
      int edited = this.editedNamedRange == null ? -1 : setting.getRanges().indexOf(this.editedNamedRange);
      float offset = index * 36.0F;
      return edited >= 0 && index > edited ? offset + 72.0F : offset;
   }

   private float draggedRangeY(float top, int count) {
      float bottom = top + Math.max(0, count - 1) * 36.0F;
      return Math.max(top, Math.min(bottom, this.mouseY - this.namedRangeDragOffset));
   }

   private void renderNamedRangeRow(
      UiRenderer renderer, NamedRangeGroupSetting setting, UiId id, NamedRange range, int index, float x, float y, float right, boolean dragged
   ) {
      int count = setting.getRanges().size();
      boolean editing = this.editedNamedRange == range && !dragged;
      float target = editing ? 1.0F : 0.0F;
      float open = this.animations.tween(id.child("editor"), "open", target, target, TransitionSpec.DURATION_160_MS);
      float height = 30.0F + 72.0F * open;
      this.painter(renderer).panel(x, y, 476.0F, height, 5.0F, dragged ? -15987700 : 234881023, 1.0F, dragged ? 1090519039 : -14408668);

      for (int column = 0; column < 2; column++) {
         for (int row = 0; row < 3; row++) {
            this.painter(renderer).roundedRect(x + 10.0F + column * 4, y + 10.0F + row * 4, 2.0F, 2.0F, 1.0F, 1090519039);
         }
      }

      this.painter(renderer).text(FontAsset.INTER, Integer.toString(index + 1), x + 24.0F, y + 8.0F, 12.0F, -2130706433);
      this.painter(renderer).text(FontAsset.INTER, range.getLabel(), x + 40.0F, y + 7.0F, 13.0F, range.isEnabled() ? -1 : -2130706433);
      if (setting.hasBounds()) {
         UiRect chip = this.namedRangeChipBounds(renderer, setting, range, x, y);
         float litTarget = !setting.coversAll(range) ? 1.0F : 0.0F;
         float lit = this.animations.tween(id.child("chip"), "lit", litTarget, litTarget, TransitionSpec.DURATION_140_MS);
         boolean hovered = this.containsPointer(chip.x(), chip.y(), chip.width(), chip.height());
         int border = !editing && !hovered ? DashboardColors.interpolate(-14408668, 654311423, lit) : 1090519039;
         this.painter(renderer).panel(chip.x(), chip.y(), chip.width(), chip.height(), 3.0F, DashboardColors.multiplyAlpha(352321535, lit), 1.0F, border);
         this.painter(renderer)
            .text(
               FontAsset.INTER,
               this.namedRangeSummary(setting, range),
               chip.x() + 6.0F,
               chip.y() + 2.0F,
               11.0F,
               DashboardColors.interpolate(-2130706433, -637534209, lit)
            );
      }

      new DashboardWidgetRenderer(this.painter(renderer)).smallChevron(DashboardIcon.DROPDOWN_CHEVRON_UP, right - 76.0F, y + 15.0F, index > 0);
      new DashboardWidgetRenderer(this.painter(renderer)).smallChevron(DashboardIcon.DROPDOWN_CHEVRON, right - 56.0F, y + 15.0F, index < count - 1);
      this.renderToggle(renderer, id.child("toggle"), right - 40.0F, y + 5.5F, 30.0F, 19.0F, 9.0F, range.isEnabled());
      if (!(open <= 0.001F)) {
         renderer.pushScissor(this.renderX(x), this.renderY(y), this.renderSize(476.0F), this.renderSize(height));
         this.renderNamedRangeEditor(renderer, setting, id, range, x, y + 30.0F, right);
         renderer.popScissor();
      }
   }

   private static String formatNamedRangeFloat(float value) {
      return value == Math.round(value) ? Integer.toString(Math.round(value)) : String.format(Locale.ROOT, "%.1f", value);
   }

   private String namedRangeSummary(NamedRangeGroupSetting setting, NamedRange range) {
      RangeBounds bounds = setting.getBounds();
      if (setting.coversAll(range)) {
         return "Any";
      } else if (range.getUpper() >= bounds.maximum()) {
         return formatNamedRangeFloat(range.getLower()) + "+";
      } else {
         return range.getLower() <= bounds.minimum()
            ? "Under " + formatNamedRangeFloat(range.getUpper())
            : formatNamedRangeFloat(range.getLower()) + RANGE_VALUE_SEPARATOR + formatNamedRangeFloat(range.getUpper());
      }
   }

   private UiRect namedRangeChipBounds(UiRenderer renderer, NamedRangeGroupSetting setting, NamedRange range, float x, float y) {
      float left = x + 40.0F + this.painter(renderer).textWidth(FontAsset.INTER, range.getLabel(), 13.0F) + 8.0F;
      float width = this.painter(renderer).textWidth(FontAsset.INTER, this.namedRangeSummary(setting, range), 11.0F) + 12.0F;
      return new UiRect(left, y + 7.0F, width, 16.0F);
   }

   private boolean editingNamedRange(NamedRangeGroupSetting setting, NamedRange range, boolean upper) {
      return this.editingNumber(setting) && this.numericNamedRange == range && this.editingUpperRange == upper;
   }

   private String namedRangeValueText(NamedRangeGroupSetting setting, NamedRange range, boolean upper) {
      if (this.editingNamedRange(setting, range, upper)) {
         return this.numericText;
      } else if (!upper) {
         return formatNamedRangeFloat(range.getLower());
      } else {
         RangeBounds bounds = setting.getBounds();
         return range.getUpper() >= bounds.maximum() ? formatNamedRangeFloat(bounds.maximum()) + "+" : formatNamedRangeFloat(range.getUpper());
      }
   }

   private float[] namedRangeTextGeometry(NamedRangeGroupSetting setting, NamedRange range, float right) {
      UiRenderer renderer = KothCombatClient.uiRenderer;
      float lower = Math.max(
         this.editingNamedRange(setting, range, false) ? 10.0F : 0.0F,
         this.painter(renderer).textWidth(FontAsset.INTER, this.namedRangeValueText(setting, range, false), 12.0F)
      );
      float upper = Math.max(
         this.editingNamedRange(setting, range, true) ? 10.0F : 0.0F,
         this.painter(renderer).textWidth(FontAsset.INTER, this.namedRangeValueText(setting, range, true), 12.0F)
      );
      float separator = this.painter(renderer).textWidth(FontAsset.INTER, RANGE_VALUE_SEPARATOR, 12.0F);
      float unit = this.painter(renderer).textWidth(FontAsset.INTER, setting.getBounds().unit(), 12.0F);
      float start = right - 10.0F - (lower + separator + upper + unit);
      return new float[]{start, start + lower, start + lower + separator, start + lower + separator + upper, lower, upper};
   }

   private UiRect rangeBandBounds(UiRenderer renderer, RangeBand band, float x, float y) {
      return new UiRect(x, y + 46.0F, this.painter(renderer).textWidth(FontAsset.INTER, band.label(), 11.0F) + 14.0F, 18.0F);
   }

   private static boolean rangeMatchesBand(NamedRangeGroupSetting setting, NamedRange range, RangeBand band) {
      RangeBounds bounds = setting.getBounds();
      float lower = Math.max(bounds.minimum(), Math.min(bounds.maximum(), band.lower()));
      float upper = Math.max(bounds.minimum(), Math.min(bounds.maximum(), band.upper()));
      return range.getLower() == lower && range.getUpper() == upper;
   }

   private void renderNamedRangeEditor(UiRenderer renderer, NamedRangeGroupSetting setting, UiId id, NamedRange range, float x, float y, float right) {
      RangeBounds bounds = setting.getBounds();
      this.painter(renderer).text(FontAsset.INTER, bounds.label(), x + 30.0F, y + 6.0F, 12.0F, -2130706433);
      boolean lowerEditing = this.editingNamedRange(setting, range, false);
      boolean upperEditing = this.editingNamedRange(setting, range, true);
      float[] positions = this.namedRangeTextGeometry(setting, range, right);
      this.painter(renderer)
         .text(FontAsset.INTER, this.namedRangeValueText(setting, range, false), positions[0], y + 7.0F, 12.0F, lowerEditing ? -1 : -1275068417);
      this.painter(renderer).text(FontAsset.INTER, RANGE_VALUE_SEPARATOR, positions[1], y + 7.0F, 12.0F, -2130706433);
      this.painter(renderer)
         .text(FontAsset.INTER, this.namedRangeValueText(setting, range, true), positions[2], y + 7.0F, 12.0F, upperEditing ? -1 : -1275068417);
      this.painter(renderer).text(FontAsset.INTER, bounds.unit(), positions[3], y + 7.0F, 12.0F, -2130706433);
      if ((lowerEditing || upperEditing) && caretVisible()) {
         this.painter(renderer).roundedRect((lowerEditing ? positions[1] : positions[3]) - 1.0F, y + 7.0F, 1.0F, 14.0F, 0.0F, -1275068417);
      }

      float lower = normalizedValue(range.getLower(), bounds.minimum(), bounds.maximum());
      float upper = normalizedValue(range.getUpper(), bounds.minimum(), bounds.maximum());
      this.renderRangeSlider(renderer, id.child("range"), x + 30.0F, y + 30.0F, 436.0F, 7.0F, lower, upper);
      float bandX = x + 30.0F;

      for (RangeBand band : setting.getBands()) {
         UiRect rectangle = this.rangeBandBounds(renderer, band, bandX, y);
         boolean selected = rangeMatchesBand(setting, range, band);
         boolean hovered = this.containsPointer(rectangle.x(), rectangle.y(), rectangle.width(), rectangle.height());
         this.painter(renderer)
            .panel(
               rectangle.x(),
               rectangle.y(),
               rectangle.width(),
               rectangle.height(),
               3.0F,
               selected ? 352321535 : 0,
               1.0F,
               !selected && !hovered ? -14408668 : 1090519039
            );
         this.painter(renderer).text(FontAsset.INTER, band.label(), rectangle.x() + 7.0F, rectangle.y() + 3.0F, 11.0F, selected ? -637534209 : -2130706433);
         bandX += rectangle.width() + 6.0F;
      }
   }

   private void renderFeatureBinding(UiRenderer renderer) {
      new DashboardWidgetRenderer(this.painter(renderer)).section(330.0F, 110.0F, 500.0F, 152.0F, 36.0F, "Main");
      this.painter(renderer).text(FontAsset.INTER, "Toggle", 342.0F, 159.5F, 14.0F, -1);
      this.renderToggle(renderer, NameRegistry.id(this.selectedFeature) + "/toggle", 788.0F, 158.0F, 30.0F, 19.0F, 9.0F, this.selectedFeature.isEnabled());
      this.renderFeatureBindKey(renderer, this.selectedFeature, 195.0F);
      this.painter(renderer).text(FontAsset.INTER, "Visible", 342.0F, 231.5F, 14.0F, -1);
      this.renderToggle(renderer, NameRegistry.id(this.selectedFeature) + "/visible", 788.0F, 230.0F, 30.0F, 19.0F, 9.0F, this.selectedFeature.isVisible());
   }

   private void renderFeatureBindKey(UiRenderer renderer, Module Module, float y) {
      this.painter(renderer).text(FontAsset.INTER, "Bind", 342.0F, y, 14.0F, -1);
      boolean capturing = this.capturingBind && this.bindingFeature == Module;
      String label = capturing ? "Press a key..." : Module.getKey().displayLabel();
      float targetWidth = Math.max(20.0F, this.painter(renderer).textWidth(FontAsset.INTER, label, 13.0F) + 12.0F);
      UiId id = UiId.ROOT.child("bind/" + NameRegistry.id(Module));
      float previousWidth = this.featureBindWidths.getOrDefault(Module, 36.0F);
      float width = this.animations.tween(id, "width", previousWidth, targetWidth, TransitionSpec.DURATION_140_MS);
      this.featureBindWidths.put(Module, width);
      this.renderBindPill(renderer, 753.0F - width, y - 5.5F, width, 27.0F, label);
      if (capturing) {
         float pulse = 0.55F + 0.45F * (float)Math.sin(System.nanoTime() / 1.0E9 * Math.PI * 2.0);
         this.painter(renderer).panel(753.0F - width, y - 5.5F, width, 27.0F, 2.0F, 0, 1.0F, DashboardColors.multiplyAlpha(-2130706433, pulse));
      }

      this.renderFeatureBindMode(renderer, Module, y - 6.0F);
   }

   private void renderBindPill(UiRenderer renderer, float x, float y, float width, float height, String label) {
      this.painter(renderer).roundedRect(x, y, width, height, 5.0F, 268435455);
      renderer.pushScissor(this.renderX(x), this.renderY(y), this.renderSize(width), this.renderSize(height));
      new DashboardWidgetRenderer(this.painter(renderer)).centeredText(FontAsset.INTER, label, x + width * 0.5F, y + 6.0F, 13.0F, -2130706433);
      renderer.popScissor();
   }

   private void renderFeatureBindMode(UiRenderer renderer, Module Module, float y) {
      float target = Module.isHoldMode() ? 1.0F : 0.0F;
      float selection = this.animations
         .tween(UiId.ROOT.child("bind/" + NameRegistry.id(Module) + "/mode"), "selection", target, target, TransitionSpec.DURATION_180_MS);
      this.painter(renderer).roundedRect(761.0F, y, 57.0F, 28.0F, 4.0F, 234881023);
      this.painter(renderer).roundedRect(761.0F + 29.0F * selection, y, 28.0F, 28.0F, 4.0F, 268435455);
      this.painter(renderer)
         .icon(DashboardIcon.BIND_TOGGLE, 769.375F, y + 8.375F, 11.25F, 11.25F, 1.0F, DashboardColors.interpolate(-4144960, 1728053247, selection));
      this.painter(renderer)
         .icon(DashboardIcon.BIND_HOLD, 797.848F, y + 5.938F, 11.162F, 15.5625F, 1.0F, DashboardColors.interpolate(-2130706433, -4144960, selection));
   }

   private static int choiceIndex(List<CharSequence> options, CharSequence value) {
      for (int index = 0; index < options.size(); index++) {
         if (Concat.contentEquals(options.get(index), value)) {
            return index;
         }
      }

      return -1;
   }

   private void renderSettingPopups(UiRenderer renderer) {
      if (this.openChoice != null) {
         List<CharSequence> options = this.choiceOptions();
         UiRect bounds = this.choicePopupLayout().popup();
         float x = bounds.x();
         float y = bounds.y();
         float width = bounds.width();
         int selected = choiceIndex(options, this.openChoice.getValue());
         float height = bounds.height();
         float opacity = this.easedProgress(this.choiceOpenedAtNanos, 180);
         this.drawShadow(renderer, x, y + 4.0F, width, height, 6.0F, 16.0F, DashboardColors.multiplyAlpha(1711276032, opacity));
         this.painter(renderer).roundedRect(x, y, width, height, 6.0F, DashboardColors.multiplyAlpha(-15987700, opacity));
         renderer.pushScissor(this.renderX(x), this.renderY(y), this.renderSize(width), this.renderSize(height));

         for (int index = 0; index < options.size(); index++) {
            float rowY = y + 3.0F + index * 26 - this.choiceScroll;
            float shown = this.easedProgress(this.choiceOpenedAtNanos + index * 26000000L, 160);
            if (!(shown <= 0.001F)) {
               boolean hovered = this.rawContainsPointer(x + 3.0F, rowY, width - 6.0F, 24.0F);
               float target = hovered ? 1.0F : 0.0F;
               float hover = this.animations
                  .tween(this.settingId(this.openChoice).child("option").child(index), "hover", target, target, TransitionSpec.DURATION_140_MS);
               int fill = index == selected ? 268435455 : DashboardColors.multiplyAlpha(352321535, hover);
               float rowX = x + 3.0F;
               float rowWidth = width - 6.0F;
               float slide = 7.0F * (1.0F - shown);
               renderer.pushScissor(this.renderX(rowX), this.renderY(rowY), this.renderSize(rowWidth), this.renderSize(24.0F));
               if (fill >>> 24 != 0) {
                  this.painter(renderer).roundedRect(rowX + slide, rowY, rowWidth, 24.0F, 4.0F, DashboardColors.multiplyAlpha(fill, shown));
               }

               this.painter(renderer)
                  .text(
                     index == selected ? FontAsset.INTER_SEMI_BOLD : FontAsset.INTER,
                     options.get(index),
                     x + 10.0F + slide,
                     rowY + 6.0F,
                     11.0F,
                     DashboardColors.multiplyAlpha(index == selected ? -1 : -2130706433, shown)
                  );
               renderer.popScissor();
            }
         }

         renderer.popScissor();
      }
   }

   private void renderSegmentedControl(
      UiRenderer renderer, String id, float x, float y, float width, float height, boolean firstSelected, String first, String second
   ) {
      this.renderSegmentedControl(renderer, id, x, y, width, height, firstSelected, first, second, true);
   }

   private void renderSegmentedControl(
      UiRenderer renderer, String id, float x, float y, float width, float height, boolean firstSelected, String first, String second, boolean firstEnabled
   ) {
      this.renderSegmentedControl(renderer, id, x, y, width, height, firstSelected, first, second, 74.0F, firstEnabled, true);
   }

   private void renderSegmentedControl(
      UiRenderer renderer,
      String id,
      float x,
      float y,
      float width,
      float height,
      boolean firstSelected,
      String first,
      String second,
      float firstWidth,
      boolean firstEnabled,
      boolean secondEnabled
   ) {
      float inset = height >= 37.0F ? 4.0F : 3.0F;
      float gap = height >= 37.0F ? 4.0F : 2.0F;
      float secondWidth = width - inset * 2.0F - gap - firstWidth;
      this.painter(renderer).panel(x, y, width, height, 8.0F, height >= 37.0F ? 184549375 : 234881023, height >= 37.0F ? 1.0F : 0.0F, 268435455);
      float target = firstSelected ? 0.0F : 1.0F;
      float selection = this.animations.tween(UiId.ROOT.child(id), "selection", target, target, TransitionSpec.DURATION_180_MS);
      float selectedX = x + inset + (firstWidth + gap) * selection;
      float selectedWidth = firstWidth + (secondWidth - firstWidth) * selection;
      this.painter(renderer).roundedRect(selectedX, y + inset, selectedWidth, height - inset * 2.0F, 6.0F, 268435455);
      new DashboardWidgetRenderer(this.painter(renderer))
         .centeredText(
            FontAsset.INTER,
            first,
            x + inset + firstWidth * 0.5F,
            y + inset + 7.0F,
            13.0F,
            firstEnabled ? DashboardColors.interpolate(-1, 1946157055, selection) : 872415231
         );
      new DashboardWidgetRenderer(this.painter(renderer))
         .centeredText(
            FontAsset.INTER,
            second,
            x + inset + firstWidth + gap + secondWidth * 0.5F,
            y + inset + 7.0F,
            13.0F,
            secondEnabled ? DashboardColors.interpolate(1946157055, -1, selection) : 872415231
         );
   }

   private List<ScriptCard> filteredScripts() {
      String query = this.scriptSearch.toLowerCase(Locale.ROOT).trim();
      List<ScriptCard> result = new ArrayList<>();

      for (ScriptCard card : this.scriptCards) {
         if ((this.publicScripts || !card.publicVisibility)
            && (!this.enabledScriptsOnly || card.enabled)
            && (query.isEmpty() || card.name.toLowerCase(Locale.ROOT).contains(query) || card.author.toLowerCase(Locale.ROOT).contains(query))) {
            result.add(card);
         }
      }

      return result;
   }

   private void renderScriptCard(UiRenderer renderer, ScriptCard card, float x, float y, float width, float height) {
      this.renderCardBackground(renderer, "cards/script/" + card.name, x, y, width, height, card.enabled);
      this.painter(renderer).roundedRect(x + 16.0F, y + 16.0F, 24.0F, 24.0F, 6.0F, 268435455);
      this.painter(renderer).icon(DashboardIcon.SCRIPT_CARD, x + 21.0F, y + 21.0F, 14.0F, 14.0F, 1.0F, -1);
      this.painter(renderer).text(FontAsset.INTER_SEMI_BOLD, card.name, x + 50.0F, y + 20.0F, 14.0F, -1);
      float badgeWidth = card.publicVisibility ? 66.0F : 70.0F;
      float badgeX = x + 477.0F - badgeWidth;
      this.painter(renderer).roundedRect(badgeX, y + 17.5F, badgeWidth, 21.0F, 6.0F, 234881023);
      this.painter(renderer).icon(card.publicVisibility ? DashboardIcon.PUBLIC : DashboardIcon.PRIVATE, badgeX + 8.0F, y + 22.0F, 12.0F, 12.0F, 1.0F, -1);
      this.painter(renderer).text(FontAsset.INTER, card.publicVisibility ? "Public" : "Private", badgeX + 25.0F, y + 21.5F, 11.0F, -1929379841);
      float textX = x + 16.0F;
      String author = "by " + card.author;
      this.painter(renderer).text(FontAsset.INTER, author, textX, y + 54.0F, 12.0F, -2130706433);
      textX += this.painter(renderer).textWidth(FontAsset.INTER, author, 12.0F) + 8.0F;
      this.painter(renderer).roundedRect(textX, y + 59.5F, 3.0F, 3.0F, 1.5F, -2130706433);
      textX += 11.0F;
      this.painter(renderer).text(FontAsset.INTER, card.typeLabel, textX, y + 54.0F, 12.0F, -2130706433);
      textX += this.painter(renderer).textWidth(FontAsset.INTER, card.typeLabel, 12.0F) + 8.0F;
      this.painter(renderer).roundedRect(textX, y + 59.5F, 3.0F, 3.0F, 1.5F, -2130706433);
      textX += 11.0F;
      this.painter(renderer).text(FontAsset.INTER, card.statusLabel, textX, y + 54.0F, 12.0F, -2130706433);
      this.drawRule(renderer, x + 16.0F, y + 82.0F, 461.0F, 1.0F, -14671840);
      this.renderToggle(renderer, "scripts/" + card.name + "/toggle", x + 16.0F, y + 102.5F, 34.0F, 20.0F, 16.0F, card.enabled);
      this.painter(renderer).text(FontAsset.INTER, card.enabled ? "Enabled" : "Disabled", x + 60.0F, y + 105.0F, 13.0F, card.enabled ? -419430401 : 1946157055);
      this.painter(renderer).panel(x + 425.0F, y + 97.0F, 52.0F, 31.0F, 8.0F, 184549375, 1.0F, -14408668);
      new DashboardWidgetRenderer(this.painter(renderer)).centeredText(FontAsset.INTER, "Edit", x + 451.0F, y + 105.0F, 13.0F, -1711276033);
   }

   private void renderNewCard(UiRenderer renderer, float x, float y, float width, float height, String label) {
      this.painter(renderer).roundedRect(x, y, width, height, 10.0F, 100663295);

      for (float offset = 10.0F; offset < width - 10.0F; offset += 16.0F) {
         float dash = Math.min(9.0F, width - 10.0F - offset);
         this.drawRule(renderer, x + offset, y, dash, 1.0F, 536870911);
         this.drawRule(renderer, x + offset, y + height - 1.0F, dash, 1.0F, 536870911);
      }

      for (float offset = 10.0F; offset < height - 10.0F; offset += 16.0F) {
         float dash = Math.min(9.0F, height - 10.0F - offset);
         this.drawRule(renderer, x, y + offset, 1.0F, dash, 536870911);
         this.drawRule(renderer, x + width - 1.0F, y + offset, 1.0F, dash, 536870911);
      }

      this.painter(renderer).icon(DashboardIcon.PLUS, x + 234.5F, y + 46.0F, 24.0F, 24.0F, 1.0F, -1);
      new DashboardWidgetRenderer(this.painter(renderer)).centeredText(FontAsset.INTER, label, x + 246.5F, y + 82.0F, 14.0F, -1929379841);
   }

   private List<String> filteredFriends() {
      String query = this.friendSearch.toLowerCase(Locale.ROOT).trim();
      List<String> result = new ArrayList<>();
      if (KothCombatClient.friendManager == null) {
         return result;
      } else {
         for (String name : KothCombatClient.friendManager.names()) {
            if (query.isEmpty() || name.toLowerCase(Locale.ROOT).contains(query)) {
               result.add(name);
            }
         }

         return result;
      }
   }

   private void renderFriendCard(UiRenderer renderer, String name, float x, float y, float width, float height) {
      this.renderCardBackground(renderer, "cards/friend/" + name, x, y, width, height, false);
      this.painter(renderer).roundedRect(x + 16.0F, y + 16.0F, 48.0F, 48.0F, 24.0F, 268435455);
      new DashboardWidgetRenderer(this.painter(renderer))
         .centeredText(FontAsset.INTER_SEMI_BOLD, name.substring(0, 1).toUpperCase(Locale.ROOT), x + 40.0F, y + 30.0F, 18.0F, -637534209);
      this.painter(renderer).text(FontAsset.INTER_SEMI_BOLD, name, x + 78.0F, y + 22.0F, 15.0F, -1);
      this.painter(renderer).text(FontAsset.INTER, "Friend", x + 78.0F, y + 45.0F, 12.0F, -2130706433);
      this.painter(renderer).panel(x + width - 86.0F, y + 24.0F, 70.0F, 31.0F, 6.0F, 184549375, 1.0F, 268435455);
      new DashboardWidgetRenderer(this.painter(renderer)).centeredText(FontAsset.INTER, "Remove", x + width - 51.0F, y + 32.0F, 12.0F, -1711276033);
   }

   private void renderCardBackground(UiRenderer renderer, String id, float x, float y, float width, float height, boolean selected) {
      float target = this.containsPointer(x, y, width, height) ? 1.0F : 0.0F;
      float hover = this.animations.tween(UiId.ROOT.child(id), "hover", target, target, TransitionSpec.DURATION_140_MS);
      this.painter(renderer)
         .panel(x, y, width, height, 10.0F, 150994943, 1.0F, DashboardColors.interpolate(selected ? 536870911 : 268435455, 872415231, hover));
   }

   private void renderPageHeader(UiRenderer renderer, String title, String description, String placeholder, boolean upload) {
      this.painter(renderer).text(FontAsset.INTER_SEMI_BOLD, title, 354.0F, 54.0F, 20.0F, -1);
      this.painter(renderer).text(FontAsset.INTER, description, 354.0F, 81.0F, 13.0F, 1728053247);
      boolean configs = title.equals("Configs");
      boolean friends = title.equals("Friends");
      String query = friends ? this.friendSearch : (configs ? this.configSearch : this.scriptSearch);
      TextInputFocus destination = friends ? TextInputFocus.FRIEND_SEARCH : (configs ? TextInputFocus.CONFIG_SEARCH : TextInputFocus.SCRIPT_SEARCH);
      boolean focused = this.textFocus == destination;
      float x = upload ? 1407.0F : 1606.0F;
      UiId identity = UiId.ROOT.child(friends ? "friends/search" : (configs ? "configs/search" : "scripts/search"));
      float target = focused ? 1.0F : 0.0F;
      float focus = this.animations.tween(identity, "focus", target, target, TransitionSpec.DURATION_140_MS);
      this.painter(renderer).panel(x, 58.0F, 260.0F, 34.0F, 6.0F, 234881023, 1.0F, DashboardColors.interpolate(-14408668, 1509949439, focus));
      this.drawGlyph(renderer, 57681, x + 12.0F, 67.0F, 16.0F, 1308622847);
      this.painter(renderer)
         .text(
            FontAsset.INTER,
            query.isEmpty() ? placeholder : query,
            x + 36.0F,
            67.5F,
            13.0F,
            query.isEmpty() ? DashboardColors.interpolate(1308622847, 872415231, focus) : -1
         );
      if (focused && caretVisible()) {
         float caretX = x + 36.0F + this.painter(renderer).textWidth(FontAsset.INTER, query, 13.0F);
         this.drawRule(renderer, caretX, 66.0F, 1.5F, 17.0F, -1);
      }

      if (!configs && !friends) {
         this.painter(renderer).panel(x + 270.0F, 58.0F, 83.0F, 34.0F, 6.0F, 234881023, 1.0F, -14408668);
         this.painter(renderer).icon(DashboardIcon.FILTER, x + 284.0F, 67.0F, 16.0F, 16.0F, 1.0F, -1);
         this.painter(renderer).text(FontAsset.INTER, this.enabledScriptsOnly ? "Reset" : "Filter", x + 308.0F, 67.5F, 13.0F, -1275068417);
      }

      if (upload) {
         this.painter(renderer).panel(x + 363.0F, 58.0F, 96.0F, 34.0F, 6.0F, 234881023, 1.0F, -14408668);
         this.drawGlyph(renderer, 57758, x + 377.0F, 67.0F, 16.0F, -1275068417);
         this.painter(renderer).text(FontAsset.INTER, "Upload", x + 401.0F, 67.5F, 13.0F, -1275068417);
      }
   }

   private void renderOverlayCard(UiRenderer renderer, Module Module, UiRect bounds, boolean selected) {
      boolean hovered = this.containsPointer(bounds.x(), bounds.y(), bounds.width(), bounds.height());
      String identity = "overlays/" + NameRegistry.id(Module);
      float state = hovered ? 1.0F : 0.0F;
      float hover = this.animations.tween(UiId.ROOT.child(identity), "hover", state, state, TransitionSpec.DURATION_140_MS);
      int border = selected ? 1728053247 : DashboardColors.interpolate(318767103, 788529151, hover);
      this.painter(renderer)
         .panel(bounds.x(), bounds.y(), bounds.width(), bounds.height(), 8.0F, DashboardColors.multiplyAlpha(352321535, 0.35F + hover * 0.65F), 1.0F, border);
      this.painter(renderer).text(FontAsset.INTER_SEMI_BOLD, Module.getName(), bounds.x() + 14.0F, bounds.y() + 13.0F, 13.0F, -1);
      this.painter(renderer).text(FontAsset.INTER, Module.getDescription(), bounds.x() + 14.0F, bounds.y() + 35.0F, 11.5F, -2130706433);
      UiRect toggle = new UiRect(bounds.x() + bounds.width() - 44.0F, bounds.y() + 22.0F, 30.0F, 19.0F);
      this.renderToggle(renderer, identity + "/toggle", toggle.x(), toggle.y(), toggle.width(), toggle.height(), 9.0F, Module.isEnabled());
   }

   private void renderModuleSearch(UiRenderer renderer) {
      boolean focused = this.textFocus == TextInputFocus.MODULE_SEARCH;
      float state = focused ? 1.0F : 0.0F;
      float focus = this.animations.tween(UiId.ROOT.child("Module/search"), "focus", state, state, TransitionSpec.DURATION_140_MS);
      this.painter(renderer).panel(342.0F, 40.0F, 1536.0F, 32.0F, 6.0F, 352321535, 1.0F, DashboardColors.interpolate(-13619152, 1509949439, focus));
      this.drawRule(renderer, 343.0F, 41.0F, 1534.0F, 1.0F, 1073741824);
      this.drawGlyph(renderer, 57681, 354.0F, 48.0F, 16.0F, 1308622847);
      boolean empty = this.moduleSearch.isEmpty();
      this.painter(renderer).text(FontAsset.INTER, empty ? "Search modules" : this.moduleSearch, 378.0F, 48.5F, 13.0F, empty ? 1308622847 : -1);
      if (focused && caretVisible()) {
         float x = 378.0F + this.painter(renderer).textWidth(FontAsset.INTER, this.moduleSearch, 13.0F);
         this.drawRule(renderer, x, 47.0F, 1.5F, 17.0F, -1);
      }

      if (!empty) {
         int results = 0;

         for (ModuleCategory moduleCategory : NameRegistry.categories()) {
            results += this.filteredFeatures(moduleCategory).size();
         }

         CharSequence label = results + (results == 1 ? " result" : " results");
         new DashboardWidgetRenderer(this.painter(renderer)).rightAlignedText(FontAsset.INTER, label, 1866.0F, 48.5F, 13.0F, -2130706433);
      }
   }

   private static boolean caretVisible() {
      return (System.currentTimeMillis() / 500L & 1L) == 0L;
   }

   private void renderToggle(UiRenderer renderer, String identity, float x, float y, float width, float height, float thumbSize, boolean enabled) {
      this.renderToggle(renderer, UiId.ROOT.child(identity), x, y, width, height, thumbSize, enabled);
   }

   private void renderToggle(UiRenderer renderer, UiId identity, float x, float y, float width, float height, float thumbSize, boolean enabled) {
      float target = enabled ? 1.0F : 0.0F;
      float position = this.animations.spring(identity, "position", target, target, SpringSpec.CRITICAL_4_5_HZ);
      float velocity = Math.abs(this.animations.velocity(identity, "position"));
      float stretch = thumbSize <= 9.01F ? Math.min(4.0F, velocity * 0.32F) : 0.0F;
      float thumbWidth = thumbSize + stretch;
      float padding = (height - thumbSize) * 0.5F;
      float left = x + padding + thumbSize * 0.5F;
      float right = x + width - padding - thumbSize * 0.5F;
      float center = left + (right - left) * position;
      this.painter(renderer).roundedRect(x, y, width, height, height * 0.5F, DashboardColors.interpolate(536870911, 1308622847, position));
      this.painter(renderer)
         .roundedRect(
            center - thumbWidth * 0.5F,
            y + (height - thumbSize) * 0.5F,
            thumbWidth,
            thumbSize,
            thumbSize * 0.5F,
            DashboardColors.interpolate(-2130706433, -4144960, position)
         );
   }

   private void drawGlyph(UiRenderer renderer, int glyph, float x, float y, float size, int color) {
      renderer.drawText(
         FontAsset.LUCIDE,
         Character.toString(glyph),
         this.renderX(x),
         this.renderY(y),
         this.renderSize(size),
         DashboardColors.multiplyAlpha(color, Math.max(0.0F, Math.min(1.0F, this.openingOpacity * this.layerOpacity)))
      );
   }

   private boolean isModuleSearchActive() {
      return !this.moduleSearch.trim().isEmpty();
   }

   private List<Module> filteredFeatures(ModuleCategory moduleCategory) {
      String query = this.moduleSearch.trim();
      List<Module> result = new ArrayList<>();

      for (Module Module : NameRegistry.features(moduleCategory, true)) {
         if (Concat.containsLowercase(Module.getName(), query) || Concat.containsLowercase(Module.getDescription(), query)) {
            result.add(Module);
         }
      }

      return result;
   }

   private static DashboardIcon categoryIcon(ModuleCategory moduleCategory) {
      return switch (moduleCategory) {
         case COMBAT -> DashboardIcon.COMBAT;
         case RENDER -> DashboardIcon.VISUALS;
         case MOVEMENT -> DashboardIcon.LEGIT;
         case WORLD -> DashboardIcon.PLANET;
         case UTILITY -> DashboardIcon.UTILITY;
         case INTERNALS -> DashboardIcon.MANAGER;
      };
   }

   private CharSequence moduleHeaderName() {
      return (CharSequence)(this.selectedFeature == null ? "Modules" : this.selectedFeature.getName());
   }

   private CharSequence moduleHeaderDescription() {
      if (this.selectedFeature == null) {
         return "";
      } else {
         CharSequence hovered = this.hoveredSettingDescription();
         return hovered.isEmpty() ? this.selectedFeature.getDescription() : hovered;
      }
   }

   private CharSequence hoveredSettingDescription() {
      for (SettingRow row : this.settingRows) {
         if (this.containsPointer(row.x(), row.y(), 476.0F, row.height())) {
            return row.setting().getDescription();
         }
      }

      return "";
   }

   private boolean containsPointer(float x, float y, float width, float height) {
      return !this.modalOpen
            && this.openChoice == null
            && this.contextMenuCardId == null
            && !this.closing
            && this.easedProgress(this.pageChangedAtNanos, 220) >= 0.98F
         ? this.mouseX >= x && this.mouseY >= y && this.mouseX <= x + width && this.mouseY <= y + height
         : false;
   }

   private void drawRule(UiRenderer renderer, float x, float y, float width, float height, int color) {
      renderer.drawRoundedRect(
         this.renderX(x),
         this.renderY(y),
         this.renderSize(width),
         Math.max(0.5F, this.renderSize(height)),
         0.0F,
         DashboardColors.multiplyAlpha(color, Math.max(0.0F, Math.min(1.0F, this.openingOpacity * this.layerOpacity)))
      );
   }

   private float selectedSidebarIndicatorY() {
      for (FeatureRow row : this.sidebarRows) {
         if (row.Module() == this.selectedFeature) {
            return row.y() + 13.0F;
         }
      }

      return this.sidebarIndicatorY;
   }

   private float progress(long startedAt, int durationMillis) {
      if (startedAt != 0L && durationMillis > 0) {
         float multiplier = this.animations.durationScale();
         return multiplier <= 0.0F ? 1.0F : Math.max(0.0F, Math.min(1.0F, (float)(System.nanoTime() - startedAt) / (durationMillis * multiplier * 1000000.0F)));
      } else {
         return 1.0F;
      }
   }

   private float easedProgress(long startedAt, int durationMillis) {
      return AnimationRegistry.ease(this.progress(startedAt, durationMillis), TransitionSpec.easeOut(durationMillis / 1000.0F));
   }

   private float renderX(float x) {
      float center = this.viewportLeft + 1920.0F * this.viewportScale * 0.5F;
      float animated = this.pivotX + (x - this.pivotX) * this.animationScale;
      return center + (animated - 960.0F + this.localOffsetX) * this.viewportScale * this.zoom;
   }

   private float renderY(float y) {
      float center = this.viewportTop + 1080.0F * this.viewportScale * 0.5F;
      float animated = this.pivotY + (y - this.pivotY) * this.animationScale + this.localOffsetY;
      return center + (animated - 540.0F) * this.viewportScale * this.zoom + this.verticalOffset * this.viewportScale;
   }

   private float renderSize(float size) {
      return size * this.viewportScale * this.zoom * this.animationScale;
   }

   private float inputX(float x) {
      float center = this.viewportLeft + 1920.0F * this.viewportScale * 0.5F;
      return 960.0F + (x - center) / Math.max(this.viewportScale * this.zoom, 1.0E-4F);
   }

   private float inputY(float y) {
      float center = this.viewportTop + 1080.0F * this.viewportScale * 0.5F + this.verticalOffset * this.viewportScale;
      return 540.0F + (y - center) / Math.max(this.viewportScale * this.zoom, 1.0E-4F);
   }

   private boolean capturesOverlayInput() {
      return this.closing || this.progress(this.openedAtNanos, 220) < 1.0F;
   }

   private void processImmediateInput() {
      this.mouseX = this.ui.mouseX();
      this.mouseY = this.ui.mouseY();
      boolean escape = this.ui.input().keyEvents().stream().anyMatch(event -> event.keyCode() == InputKey.ESCAPE.code());
      if (escape) {
         this.processQueuedKeyboard();
      } else {
         if (this.capturingBind) {
            for (int button = 0; button < InputState.INPUT_COUNT; button++) {
               if (this.ui.input().wasPressed(button)) {
                  this.capturingBind = !this.assignCapturedBinding(InputKey.fromMouseCode(button));
                  return;
               }
            }
         }

         if (this.modalOpen) {
            this.handleModalInput();
            this.processQueuedKeyboard();
         } else if (this.openChoice != null) {
            this.processChoicePopupInput();
         } else if (this.handleContextMenuInput()) {
            this.processQueuedKeyboard();
         } else {
            boolean sidebarHovered = this.mouseY >= 140.0F
               && this.mouseY < 140.0F + DashboardLayout.availableContentHeight()
               && this.mouseX >= 30.0F
               && this.mouseX <= 300.0F;
            if (sidebarHovered && Math.abs(this.ui.input().verticalScroll()) > 0.0) {
               float maximum = Math.max(0.0F, this.sidebarContentHeight - DashboardLayout.availableContentHeight() + 40.0F);
               this.sidebarScroll = Math.max(0.0F, Math.min(maximum, this.sidebarScroll - (float)this.ui.input().verticalScroll() * 40.0F));
            }

            if (sidebarHovered) {
               for (FeatureRow row : this.sidebarRows) {
                  if (row.Module() == null) {
                     UiId id = UiId.ROOT.child("sidebar/ModuleCategory").child(row.moduleCategory().name);
                     if (this.ui.interact(id, new UiRect(42.0F, row.y(), 246.0F, 40.0F)).clicked()) {
                        this.expandedCategory = this.expandedCategory == row.moduleCategory() ? null : row.moduleCategory();
                        this.changePage(DashboardPage.Module);
                     }
                  } else if (!(row.visibility() <= 0.5F)) {
                     String id = "sidebar/Module/" + NameRegistry.id(row.Module());
                     if (this.ui.interact(id, new UiRect(51.0F, row.y(), 237.0F, 32.0F)).clicked()) {
                        this.expandedCategory = row.moduleCategory();
                        this.selectFeature(row.Module());
                        this.setModuleSearch("");
                        this.processQueuedKeyboard();
                        return;
                     }
                  }
               }
            }

            if (this.ui.interact("sidebar/configs", new UiRect(42.0F, this.sidebarFooterY, 246.0F, 40.0F)).clicked()) {
               this.copiesSourceId = null;
               if (KothCombatClient.ModuleConfig != null) {
                  KothCombatClient.ModuleConfig.saveAsync("_autosave");
               }

               this.requestRefresh();
               this.changePage(DashboardPage.CONFIGS);
            }

            if (this.ui.interact("sidebar/friends", new UiRect(42.0F, this.sidebarFooterY + 52.0F, 246.0F, 40.0F)).clicked()) {
               this.changePage(DashboardPage.FRIENDS);
            }

            if (this.ui.interact("sidebar/overlays", new UiRect(42.0F, this.sidebarFooterY + 104.0F, 246.0F, 40.0F)).clicked()) {
               this.changePage(DashboardPage.OVERLAYS);
            }

            if (this.ui.interact("sidebar/hud-editor", new UiRect(42.0F, this.sidebarFooterY + 156.0F, 246.0F, 40.0F)).clicked()) {
               MinecraftRenderState.setScreen(new HudEditorScreen());
            } else {
               if (this.easedProgress(this.pageChangedAtNanos, 220) >= 0.98F) {
                  this.ui.pushClip(new UiRect(330.0F, 30.0F, 1560.0F, 1020.0F));
                  switch (this.page) {
                     case Module:
                        this.handleModuleInput();
                        break;
                     case OVERLAYS:
                        this.handleOverlayInput();
                        break;
                     case CONFIGS:
                        this.handleConfigsInput();
                        break;
                     case FRIENDS:
                        this.handleFriendsInput();
                        break;
                     case SCRIPTS:
                        this.handleScriptsInput();
                        break;
                     case EDITOR:
                        this.handleEditorInput();
                  }

                  this.ui.popClip();
               }

               this.processQueuedKeyboard();
            }
         }
      }
   }

   private void processChoicePopupInput() {
      List<CharSequence> options = this.choiceOptions();
      UiRect bounds = this.choicePopupLayout().popup();
      int last = Math.max(0, options.size() - 1);
      float lastOpacity = this.easedProgress(this.choiceOpenedAtNanos + last * 26000000L, 160);
      if (bounds.contains(this.mouseX, this.mouseY)) {
         if (lastOpacity > 0.75F && Math.abs(this.ui.input().verticalScroll()) > 0.0) {
            float maximum = Math.max(0.0F, options.size() * 26 + 6 - bounds.height());
            this.choiceScroll = Math.max(0.0F, Math.min(maximum, this.choiceScroll - (float)this.ui.input().verticalScroll() * 22.0F));
         }

         this.ui.pushClip(bounds);

         for (int index = 0; index < options.size(); index++) {
            UiRect row = new UiRect(bounds.x() + 3.0F, bounds.y() + 3.0F + index * 26 - this.choiceScroll, bounds.width() - 6.0F, 24.0F);
            float opacity = this.easedProgress(this.choiceOpenedAtNanos + index * 26000000L, 160);
            if (opacity > 0.75F && this.ui.interact(this.settingId(this.openChoice).child("option").child(index), row).clicked()) {
               this.openChoice.setValue(options.get(index));
               this.openChoice = null;
               this.ui.popClip();
               this.processQueuedKeyboard();
               return;
            }
         }

         this.ui.popClip();
         this.processQueuedKeyboard();
      } else {
         if (this.ui.input().wasPressed(InputKey.MOUSE_LEFT.code())) {
            this.openChoice = null;
         }

         this.processQueuedKeyboard();
      }
   }

   private boolean assignCapturedBinding(InputKey key) {
      if (this.bindingSetting != null) {
         this.bindingSetting.setKey(key);
         return true;
      } else {
         return this.bindingFeature == null ? true : NameRegistry.assignBinding(this.bindingFeature, key) != AssignmentResult.RESERVED;
      }
   }

   private void selectFeature(Module Module) {
      this.selectedFeature = Module;
      this.openColorPicker = null;
      this.openRegistryPicker = null;
      this.changePage(DashboardPage.Module);
   }

   private void setModuleSearch(String value) {
      this.moduleSearch = value;
      this.sidebarScroll = 0.0F;
      if (value.isEmpty()) {
         this.textFocus = TextInputFocus.NONE;
      }
   }

   private void changePage(DashboardPage next) {
      int moduleIndex = this.selectedFeatureIndex();

      int index = switch (next) {
         case Module -> moduleIndex;
         case OVERLAYS -> 20004;
         case CONFIGS -> 20000;
         case FRIENDS -> 20003;
         case SCRIPTS -> 20001;
         case EDITOR -> 20002;
      };
      if (next != this.page || index != this.keyboardNavigationIndex) {
         this.pageTransitionDirection = Integer.compare(index, this.keyboardNavigationIndex);
         if (this.pageTransitionDirection == 0) {
            this.pageTransitionDirection = 1;
         }

         this.keyboardNavigationIndex = index;
         this.page = next;
         this.pageChangedAtNanos = System.nanoTime();
         if (next != DashboardPage.Module) {
            this.moduleSearch = "";
         }

         if (next == DashboardPage.EDITOR) {
            this.editorPulseStartedNanos = this.pageChangedAtNanos;
         }

         this.textFocus = TextInputFocus.NONE;
         this.openChoice = null;
         this.capturingBind = false;
      }
   }

   private void processQueuedKeyboard() {
      this.suppressCharacters = false;

      for (KeyStroke event : this.ui.input().keyEvents()) {
         this.processKeyStroke(event.keyCode(), event.scanCode(), event.modifiers());
      }

      if (!this.suppressCharacters) {
         for (int character : this.ui.input().characters()) {
            this.processCharacter(character);
         }
      }
   }

   private boolean processCharacter(int character) {
      if (character >= 32 && character != 127) {
         if (this.textFocus == TextInputFocus.NONE && this.page == DashboardPage.Module && !this.modalOpen && this.openChoice == null && !this.capturingBind) {
            this.textFocus = TextInputFocus.MODULE_SEARCH;
         }

         if (this.textFocus == TextInputFocus.NONE) {
            return false;
         } else if (this.textFocus == TextInputFocus.EDITOR) {
            this.editor.insert(Character.toString(character));
            return true;
         } else if (this.textFocus == TextInputFocus.SETTING_NUMBER) {
            boolean accepted = character >= 48 && character <= 57
               || character == 46
                  && this.numericText.indexOf(46) < 0
                  && (
                     this.numericSetting instanceof FloatSetting
                        || this.numericSetting instanceof FloatRangeSetting
                        || this.numericSetting instanceof NamedRangeGroupSetting
                  )
               || character == 45 && this.numericText.isEmpty();
            if (accepted && this.numericText.length() < 12) {
               this.numericText = this.numericText + (char)character;
            }

            return true;
         } else {
            String text = this.focusedText();
            int limit = this.textFocus == TextInputFocus.SETTING_TEXT && this.textSetting != null
               ? this.textSetting.getMaximumLength()
               : (this.textFocus == TextInputFocus.MODAL_DESCRIPTION ? 72 : (this.textFocus == TextInputFocus.MODAL_NAME ? 28 : 42));
            if (text.codePointCount(0, text.length()) >= limit) {
               return true;
            } else {
               this.setFocusedText(text + Character.toString(character));
               return true;
            }
         }
      } else {
         return false;
      }
   }

   private boolean processKeyStroke(int key, int scanCode, int modifiers) {
      if (!this.capturingBind) {
         if (key == InputKey.ESCAPE.code()) {
            if (this.modalOpen) {
               this.closeConfigModal();
               return true;
            } else if (this.openChoice != null) {
               this.openChoice = null;
               return true;
            } else if (this.contextMenuCardId != null) {
               this.closeContextMenu();
               return true;
            } else if (this.textFocus != TextInputFocus.NONE) {
               if (this.textFocus == TextInputFocus.MODULE_SEARCH) {
                  this.moduleSearch = "";
               }

               this.textFocus = TextInputFocus.NONE;
               return true;
            } else {
               if (this.page == DashboardPage.EDITOR) {
                  this.changePage(DashboardPage.SCRIPTS);
               } else {
                  this.beginClosing();
               }

               return true;
            }
         } else if (this.textFocus == TextInputFocus.EDITOR) {
            return this.handleEditorKey(key, modifiers);
         } else if (this.textFocus == TextInputFocus.NONE) {
            return false;
         } else {
            String text = this.focusedText();
            if (key == InputKey.BACKSPACE.code() && !text.isEmpty()) {
               boolean word = (modifiers & 10) != 0;
               int end = word ? previousInputWord(text) : text.offsetByCodePoints(text.length(), -1);
               this.setFocusedText(text.substring(0, end));
               return true;
            } else if (key != InputKey.ENTER.code() && key != InputKey.KEYPAD_ENTER.code()) {
               return false;
            } else {
               if (this.modalOpen) {
                  this.commitConfigModal();
               } else if (this.textFocus == TextInputFocus.FRIEND_NAME) {
                  this.addFriend();
               } else if (this.textFocus == TextInputFocus.SETTING_NUMBER) {
                  this.commitNumericInput();
               } else if (this.textFocus == TextInputFocus.MODULE_SEARCH) {
                  Module Module = this.firstSearchResult();
                  if (Module != null) {
                     this.expandedCategory = Module.getCategory();
                     this.selectFeature(Module);
                  }

                  this.setModuleSearch("");
               } else {
                  this.textFocus = TextInputFocus.NONE;
               }

               return true;
            }
         }
      } else {
         if (key != InputKey.ESCAPE.code() && key != InputKey.DELETE.code() && key != InputKey.BACKSPACE.code()) {
            this.capturingBind = !this.assignCapturedBinding(InputKey.fromCode(key));
         } else {
            this.assignCapturedBinding(InputKey.NONE);
            this.capturingBind = false;
         }

         this.suppressCharacters = true;
         return true;
      }
   }

   private static int previousInputWord(String text) {
      int index = text.length();

      while (index > 0 && Character.isWhitespace(text.charAt(index - 1))) {
         index--;
      }

      while (index > 0 && !Character.isWhitespace(text.charAt(index - 1))) {
         index--;
      }

      return index;
   }

   private String focusedText() {
      return switch (this.textFocus) {
         case SETTING_TEXT -> this.settingText;
         case SETTING_NUMBER -> this.numericText;
         case CONFIG_SEARCH -> this.configSearch;
         case SCRIPT_SEARCH -> this.scriptSearch;
         case FRIEND_SEARCH -> this.friendSearch;
         case FRIEND_NAME -> this.friendName;
         case PICKER_SEARCH -> this.registrySearch;
         case MULTI_SEARCH -> this.searchedMultiChoice == null
            ? ""
            : (String)this.multiChoiceSearches.getOrDefault(this.settingId(this.searchedMultiChoice), "");
         case MODULE_SEARCH -> this.moduleSearch;
         case MODAL_NAME -> this.modalName;
         case MODAL_DESCRIPTION -> this.modalDescription;
         default -> "";
      };
   }

   private void setFocusedText(String text) {
      switch (this.textFocus) {
         case SETTING_TEXT:
            this.settingText = text;
            if (this.textSetting != null) {
               this.textSetting.setText(text);
            }
            break;
         case SETTING_NUMBER:
            this.numericText = text;
            break;
         case CONFIG_SEARCH:
            this.configSearch = text;
            break;
         case SCRIPT_SEARCH:
            this.scriptSearch = text;
            break;
         case FRIEND_SEARCH:
            this.friendSearch = text;
            break;
         case FRIEND_NAME:
            this.friendName = text;
            break;
         case PICKER_SEARCH:
            this.registrySearch = text;
            this.registryScroll = 0.0F;
            break;
         case MULTI_SEARCH:
            if (this.searchedMultiChoice != null) {
               this.multiChoiceSearches.put(this.settingId(this.searchedMultiChoice), text);
               this.multiChoiceScroll.remove(this.settingId(this.searchedMultiChoice));
            }
            break;
         case MODULE_SEARCH:
            this.setModuleSearch(text);
            break;
         case MODAL_NAME:
            this.modalName = text;
            break;
         case MODAL_DESCRIPTION:
            this.modalDescription = text;
      }
   }

   private Module firstSearchResult() {
      for (ModuleCategory moduleCategory : NameRegistry.categories()) {
         List<Module> features = this.filteredFeatures(moduleCategory);
         if (!features.isEmpty()) {
            return features.getFirst();
         }
      }

      return null;
   }

   private void beginClosing() {
      if (!this.closing) {
         this.closing = true;
         this.closingAtNanos = System.nanoTime();
         this.ui.setEnabled(false);
         this.capturingBind = false;
         this.selectingEditorText = false;
      }
   }

   private void commitNumericInput() {
      Setting setting = this.numericSetting;
      NamedRange range = this.numericNamedRange;
      String text = this.numericText.trim();
      boolean upper = this.editingUpperRange;
      this.textFocus = TextInputFocus.NONE;
      this.numericSetting = null;
      this.numericNamedRange = null;
      this.numericText = "";
      if (setting != null && !text.isEmpty()) {
         try {
            float value = Float.parseFloat(text);
            if (setting instanceof FloatSetting number) {
               number.setValue(value);
            } else if (setting instanceof IntSetting number) {
               number.setValue(Math.round(value));
            } else if (setting instanceof FloatRangeSetting number) {
               float step = number.getStep();
               float snapped = step > 0.0F ? Math.round(value / step) * step : value;
               if (upper) {
                  number.setUpper(number.isOutOfRangeAllowed() ? snapped : Math.clamp(snapped, number.getLower(), number.getMaximum()));
               } else {
                  number.setLower(number.isOutOfRangeAllowed() ? snapped : Math.clamp(snapped, number.getMinimum(), number.getUpper()));
               }
            } else if (setting instanceof NamedRangeGroupSetting group) {
               this.setNamedRangeEndpoint(group, range, value, upper);
            }
         } catch (NumberFormatException var12) {
         }
      }
   }

   private void setNamedRangeEndpoint(NamedRangeGroupSetting setting, NamedRange range, float value, boolean upper) {
      RangeBounds bounds = setting.getBounds();
      if (bounds != null && range != null) {
         float step = bounds.step();
         float snapped = step > 0.0F ? Math.round(value / step) * step : value;
         if (upper) {
            setting.setRange(range, range.getLower(), Math.max(snapped, range.getLower()));
         } else {
            setting.setRange(range, Math.min(snapped, range.getUpper()), range.getUpper());
         }
      }
   }

   private boolean handleEditorKey(int key, int modifiers) {
      boolean control = (modifiers & 2) != 0;
      boolean shift = (modifiers & 1) != 0;
      InputKey input = InputKey.fromCode(key);
      if (control) {
         switch (input) {
            case S:
               this.saveEditorScript();
               return true;
            case R:
               this.compileEditorScript();
               return true;
            case A:
               this.editor.setSelectionAnchor(0);
               this.editor.setCaret(this.editor.text().length());
               this.editor.revealCaret();
               return true;
            case C:
               this.editor.copySelection();
               return true;
            case X:
               if (this.editor.hasSelection()) {
                  this.editor.copySelection();
                  this.editor.deleteSelection();
               }

               return true;
            case V:
               String clipboard = MinecraftClient.getInstance().keyboard.getClipboard();
               this.editor.insert(clipboard == null ? "" : clipboard.replace("\r\n", "\n").replace('\r', '\n'));
               return true;
         }
      }

      switch (input) {
         case BACKSPACE:
            this.editor.deleteBackward(control);
            break;
         case DELETE:
            this.editor.deleteForward(control);
            break;
         case LEFT:
            this.editor.moveHorizontal(-1, shift, control);
            break;
         case RIGHT:
            this.editor.moveHorizontal(1, shift, control);
            break;
         case HOME:
            this.editor.prepareSelection(shift);
            this.editor.setCaret(control ? 0 : this.editor.lineStart(this.editor.caret()));
            this.editor.revealCaret();
            break;
         case END:
            this.editor.prepareSelection(shift);
            this.editor.setCaret(control ? this.editor.text().length() : this.editor.lineEnd(this.editor.caret()));
            this.editor.revealCaret();
            break;
         case UP:
            this.editor.prepareSelection(shift);
            this.editor.moveVertical(-1);
            break;
         case DOWN:
            this.editor.prepareSelection(shift);
            this.editor.moveVertical(1);
            break;
         case ENTER:
         case KEYPAD_ENTER:
            this.editor.insert("\n");
            break;
         case TAB:
            this.editor.insert("    ");
            break;
         default:
            return false;
      }

      return true;
   }

   private void handleEditorInput() {
      UiRect code = new UiRect(386.0F, 96.0F, 1490.0F, 844.0F);
      if (this.textFocus == TextInputFocus.EDITOR && this.ui.input().wasPressed(InputKey.MOUSE_LEFT.code()) && !code.contains(this.mouseX, this.mouseY)) {
         this.textFocus = TextInputFocus.NONE;
      }

      if (this.ui.interact("editor/back", new UiRect(354.0F, 47.0F, 32.0F, 32.0F)).clicked()) {
         this.changePage(DashboardPage.SCRIPTS);
      } else {
         if (this.ui.interact("editor/import", new UiRect(1610.0F, 46.0F, 93.0F, 34.0F)).clicked()) {
            this.editor.replaceText(DEFAULT_SCRIPT);
            this.editor.setCaret(this.editor.text().length());
            this.editor.clearSelection();
            this.editor.setSaved(false);
            this.editorPulseStartedNanos = System.nanoTime();
         }

         if (this.ui.interact("editor/save", new UiRect(1713.0F, 46.5F, 62.0F, 33.0F)).clicked()) {
            this.saveEditorScript();
         }

         if (this.ui.interact("editor/compile", new UiRect(1785.0F, 46.5F, 81.0F, 33.0F)).clicked()) {
            this.compileEditorScript();
         }

         Interaction interaction = this.ui.interact("editor/code", code);
         if (interaction.pressed()) {
            this.textFocus = TextInputFocus.EDITOR;
            this.editor.placeCaret(this.mouseX, this.mouseY);
            this.editor.setSelectionAnchor(this.editor.caret());
            this.selectingEditorText = true;
            this.editor.resetAutoScroll();
         }

         if (interaction.held() && this.selectingEditorText) {
            this.editor.autoScroll(this.mouseY, this.deltaSeconds);
            this.editor.placeCaret(this.mouseX, this.mouseY);
            this.editor.revealCaret();
         }

         if (interaction.released()) {
            this.editor.placeCaret(this.mouseX, this.mouseY);
            this.selectingEditorText = false;
            this.editor.resetAutoScroll();
            if (this.editor.selectionAnchor() == this.editor.caret()) {
               this.editor.clearSelection();
            }
         }

         if (Math.abs(this.ui.input().verticalScroll()) > 0.0 && new UiRect(330.0F, 96.0F, 1560.0F, 844.0F).contains(this.mouseX, this.mouseY)) {
            int count = this.editor.lines().length;
            int maximum = Math.max(0, count - DashboardLayout.visibleEditorLines());
            this.editor
               .setFirstVisibleLine(Math.max(0, Math.min(maximum, this.editor.firstVisibleLine() - (int)Math.signum(this.ui.input().verticalScroll()) * 3)));
         }

         int count = this.editor.lines().length;
         if (count > DashboardLayout.visibleEditorLines()) {
            float thumbHeight = Math.max(40.0F, 828.0F * DashboardLayout.visibleEditorLines() / count);
            float range = count - DashboardLayout.visibleEditorLines();
            float y = 104.0F + (828.0F - thumbHeight) * this.editor.displayedFirstLine() / range;
            Interaction scrollbar = this.ui.interact("editor/scrollbar", new UiRect(1878.0F, y - 4.0F, 13.0F, thumbHeight + 8.0F));
            if (!scrollbar.pressed() && !scrollbar.held()) {
               return;
            }

            float fraction = (this.mouseY - 104.0F - thumbHeight * 0.5F) / (828.0F - thumbHeight);
            this.editor.setFirstVisibleLine(Math.round(Math.max(0.0F, Math.min(1.0F, fraction)) * range));
         }
      }
   }

   private void handleScriptsInput() {
      if (this.textFocus == TextInputFocus.SCRIPT_SEARCH
         && this.ui.input().wasPressed(InputKey.MOUSE_LEFT.code())
         && !new UiRect(1407.0F, 58.0F, 260.0F, 34.0F).contains(this.mouseX, this.mouseY)) {
         this.textFocus = TextInputFocus.NONE;
      }

      if (this.ui.interact("scripts/public", new UiRect(354.0F, 112.0F, 82.0F, 37.0F)).clicked()) {
         this.publicScripts = true;
      }

      if (this.ui.interact("scripts/private", new UiRect(436.0F, 112.0F, 82.0F, 37.0F)).clicked()) {
         this.publicScripts = false;
      }

      if (this.ui.interact("scripts/search", new UiRect(1407.0F, 58.0F, 260.0F, 34.0F)).clicked()) {
         this.textFocus = TextInputFocus.SCRIPT_SEARCH;
      }

      if (this.ui.interact("scripts/filter", new UiRect(1677.0F, 58.0F, 83.0F, 34.0F)).clicked()) {
         this.enabledScriptsOnly = !this.enabledScriptsOnly;
      }

      this.ui.interact("scripts/upload", new UiRect(1770.0F, 58.0F, 96.0F, 34.0F));
      List<ScriptCard> cards = this.filteredScripts();
      int count = Math.min(cards.size(), 6);

      for (int index = 0; index < count; index++) {
         float x = 354 + index % 3 * 509;
         float y = 165 + index / 3 * 160;
         ScriptCard card = cards.get(index);
         if (this.ui.interact("scripts/" + card.name + "/toggle", new UiRect(x + 16.0F, y + 97.0F, 110.0F, 31.0F)).clicked()) {
            Module loaded = ScriptFiles.loadedScript(card.name);
            if (loaded == null) {
               ScriptFiles.reloadWithDiagnostics(card.name);
               loaded = ScriptFiles.loadedScript(card.name);
            }

            if (loaded != null) {
               loaded.toggle();
            }

            card.enabled = loaded != null && loaded.isEnabled();
         }

         if (this.ui.interact("scripts/" + card.name + "/edit", new UiRect(x + 425.0F, y + 97.0F, 52.0F, 31.0F)).clicked()) {
            this.openScript(this.scriptCards.indexOf(card));
         }
      }

      float xx = 354 + count % 3 * 509;
      float yx = 165 + count / 3 * 160;
      if (this.ui.interact("scripts/new", new UiRect(xx, yx, 493.0F, 144.0F)).clicked()) {
         this.openScript(-1);
      }
   }

   private void openScript(int index) {
      this.selectedScriptIndex = index;
      this.editor.replaceText(index >= 0 ? ScriptFiles.readSource(this.scriptCards.get(index).name) : DEFAULT_SCRIPT);
      this.editor.setCaret(index >= 0 ? 0 : this.editor.text().length());
      this.editor.clearSelection();
      this.selectingEditorText = false;
      this.editor.resetAutoScroll();
      this.editor.setFirstVisibleLine(0);
      this.editor.setSaved(index >= 0);
      this.editorOutput.clear();
      if (index >= 0) {
         Module loaded = ScriptFiles.loadedScript(this.scriptCards.get(index).name);
         this.editorOutput.add(loaded == null ? "not loaded — run to compile" : "loaded as " + loaded.getName());
      } else {
         this.editorOutput.add("new script — save to create the file");
      }

      this.changePage(DashboardPage.EDITOR);
   }

   private void refreshScriptCards() {
      this.scriptCards.clear();

      for (String filename : ScriptFiles.listFilenames()) {
         Module Module = ScriptFiles.loadedScript(filename);
         this.scriptCards
            .add(
               new ScriptCard(
                  filename,
                  "Local",
                  "JS",
                  ScriptFiles.describeFile(filename),
                  this.publicScripts,
                  Module != null && Module.isEnabled(),
                  ScriptFiles.readSource(filename)
               )
            );
      }
   }

   private String unusedScriptFilename() {
      List<String> filenames = ScriptFiles.listFilenames();
      int suffix = 1;

      while (true) {
         String filename = suffix == 1 ? "untitled.js" : "untitled-" + suffix + ".js";
         if (!filenames.contains(filename)) {
            return filename;
         }

         suffix++;
      }
   }

   private int scriptIndex(String filename) {
      for (int index = 0; index < this.scriptCards.size(); index++) {
         if (this.scriptCards.get(index).name.equals(filename)) {
            return index;
         }
      }

      return -1;
   }

   private void saveEditorScript() {
      String filename = this.selectedScriptIndex < 0 ? this.unusedScriptFilename() : this.scriptCards.get(this.selectedScriptIndex).name;
      this.editorOutput.clear();
      if (!ScriptFiles.writeSource(filename, this.editor.text())) {
         this.editorOutput.add("could not write " + filename);
      } else {
         this.refreshScriptCards();
         this.selectedScriptIndex = this.scriptIndex(filename);
         this.editor.setSaved(true);
         this.editorOutput.add("saved " + filename);
         this.editorPulseStartedNanos = System.nanoTime();
      }
   }

   private void compileEditorScript() {
      this.saveEditorScript();
      if (this.selectedScriptIndex >= 0) {
         String filename = this.scriptCards.get(this.selectedScriptIndex).name;
         List<String> diagnostics = ScriptFiles.reloadWithDiagnostics(filename);
         this.refreshScriptCards();
         this.selectedScriptIndex = this.scriptIndex(filename);
         this.editorOutput.addAll(diagnostics);
         this.editorPulseStartedNanos = System.nanoTime();
      }
   }

   private void processSettingsInput() {
      for (SettingRow row : this.settingRows) {
         Setting setting = row.setting();
         UiId id = this.settingId(setting);
         float x = row.x();
         float y = row.y();
         if (setting instanceof BooleanSetting toggle) {
            if (this.ui.interact(id, new UiRect(x + 446.0F, y + 6.0F, 30.0F, 19.0F)).clicked()) {
               toggle.setValue(!toggle.getValue());
            }
         } else if (setting instanceof FloatSetting number) {
            if (!this.handleScalarNumberInput(setting, x, y)) {
               Interaction drag = this.ui.interact(id, new UiRect(x, y + 23.0F, 476.0F, 28.0F));
               if (drag.pressed() || drag.held()) {
                  float fraction = DashboardLayout.sliderValue(this.mouseX, x, 476.0F, 16.0F);
                  number.setValue(sliderSettingValue(fraction, number.getMinimum(), number.getMaximum(), number.getStep()));
               }
            }
         } else if (setting instanceof IntSetting numberx) {
            if (!this.handleScalarNumberInput(setting, x, y)) {
               Interaction drag = this.ui.interact(id, new UiRect(x, y + 23.0F, 476.0F, 28.0F));
               if (drag.pressed() || drag.held()) {
                  float fraction = DashboardLayout.sliderValue(this.mouseX, x, 476.0F, 16.0F);
                  numberx.setValue(Math.round(sliderSettingValue(fraction, numberx.getMinimum(), numberx.getMaximum(), 1.0F)));
               }
            }
         } else if (setting instanceof FloatRangeSetting range) {
            if (!this.handleRangeNumberInput(range, x, y)) {
               Interaction drag = this.ui.interact(id, new UiRect(x, y + 23.0F, 476.0F, 28.0F));
               float fraction = DashboardLayout.sliderValue(this.mouseX, x, 476.0F, 16.0F);
               if (drag.pressed()) {
                  float lower = normalizedValue(range.getLower(), range.getMinimum(), range.getMaximum());
                  float upper = normalizedValue(range.getUpper(), range.getMinimum(), range.getMaximum());
                  this.draggingUpperRange = Math.abs(fraction - upper) <= Math.abs(fraction - lower);
                  this.draggedFloatRange = range;
               }

               if ((drag.pressed() || drag.held()) && this.draggedFloatRange == range) {
                  float value = sliderSettingValue(fraction, range.getMinimum(), range.getMaximum(), range.getStep());
                  if (this.draggingUpperRange) {
                     if (value < range.getLower()) {
                        range.setUpper(range.getLower());
                        range.setLower(value);
                        this.draggingUpperRange = false;
                     } else {
                        range.setUpper(value);
                     }
                  } else if (value > range.getUpper()) {
                     range.setLower(range.getUpper());
                     range.setUpper(value);
                     this.draggingUpperRange = true;
                  } else {
                     range.setLower(value);
                  }
               }
            }
         } else if (setting instanceof ChoiceSetting choice) {
            float width = Math.max(42.0F, this.painter(KothCombatClient.uiRenderer).textWidth(FontAsset.INTER, choice.getValue(), 13.0F) + 33.0F);
            UiRect bounds = new UiRect(x + 476.0F - width, y + 2.0F, width, 27.0F);
            if (this.ui.interact(id, bounds).clicked()) {
               this.toggleChoicePopup(choice, new UiRect(x + 476.0F - width, y + 2.0F, width, 27.0F));
            }
         } else if (setting instanceof MultiChoiceSetting choices) {
            this.handleMultiChoiceInput(choices, id, x, y);
         } else if (setting instanceof ColorSetting color) {
            if (this.ui.interact(id, new UiRect(x + 412.0F, y, 64.0F, 31.0F)).clicked()) {
               this.openColorPicker = this.openColorPicker == color ? null : color;
               if (this.openColorPicker != null) {
                  this.openRegistryPicker = null;
               }
            }
         } else if (setting instanceof RegistryListSetting<?> registry) {
            if (this.ui.interact(id, new UiRect(x + 412.0F, y, 64.0F, 31.0F)).clicked()) {
               this.openRegistryPicker = this.openRegistryPicker == registry ? null : registry;
               this.registrySearch = "";
               this.registryScroll = 0.0F;
               if (this.openRegistryPicker != null) {
                  this.openColorPicker = null;
                  if (this.textFocus == TextInputFocus.PICKER_SEARCH) {
                     this.textFocus = TextInputFocus.NONE;
                  }
               }
            }
         } else if (setting instanceof KeybindSetting key) {
            float width = Math.max(36.0F, this.painter(KothCombatClient.uiRenderer).textWidth(FontAsset.INTER, this.settingKeyLabel(key), 13.0F) + 16.0F);
            if (this.ui.interact(id, new UiRect(x + 476.0F - width, y + 2.0F, width, 27.0F)).clicked()) {
               this.bindingSetting = key;
               this.bindingFeature = null;
               this.capturingBind = true;
               this.textFocus = TextInputFocus.NONE;
            }
         } else if (setting instanceof TextSetting text) {
            if (this.ui.interact(id, new UiRect(x, y + 30.0F, 476.0F, 32.0F)).clicked()) {
               this.textFocus = TextInputFocus.SETTING_TEXT;
               this.textSetting = text;
               this.settingText = text.getText();
            }
         } else if (setting instanceof HotbarSlotsSetting slots) {
            for (int slot = 0; slot < 9; slot++) {
               if (this.ui.interact(id.child(slot), new UiRect(x + slot * 53, y + 32.0F, 46.0F, 32.0F)).clicked()) {
                  slots.toggle(slot);
               }
            }
         } else if (setting instanceof NamedRangeGroupSetting ranges) {
            this.handleNamedRangesInput(ranges, id, x, y);
         } else if (setting instanceof CustomWidgetSetting custom && custom.getColumnCount() > 1) {
            float height = custom.getHeight();
            if (this.ui.interact(id.child("prev"), previewArrowBounds(x, y, height, false)).clicked()) {
               custom.setLayoutIndex(custom.getLayoutIndex() - 1);
            }

            if (this.ui.interact(id.child("next"), previewArrowBounds(x, y, height, true)).clicked()) {
               custom.setLayoutIndex(custom.getLayoutIndex() + 1);
            }
         }
      }

      if (this.openColorPicker != null && this.unusedSettingColumn() >= 0) {
         this.handleColorPickerInput();
      }

      if (this.openRegistryPicker != null && this.unusedSettingColumn() >= 0) {
         this.handleRegistryPickerInput();
      }
   }

   private static float sliderSettingValue(float fraction, float minimum, float maximum, float step) {
      return LayoutMath.snapAndClamp(minimum + fraction * (maximum - minimum), minimum, maximum, step);
   }

   private boolean handleScalarNumberInput(Setting setting, float x, float y) {
      float width = Math.max(24.0F, this.painter(KothCombatClient.uiRenderer).textWidth(FontAsset.INTER, this.scalarValueText(setting), 12.0F));
      UiRect bounds = new UiRect(x + 476.0F - width - 6.0F, y + 5.0F, width + 12.0F, 17.0F);
      boolean clicked = this.ui.interact(this.settingId(setting).child("value"), bounds).clicked();
      if (this.editingNumber(setting)) {
         if (this.ui.input().wasPressed(InputKey.MOUSE_LEFT.code()) && !bounds.contains(this.mouseX, this.mouseY)) {
            this.commitNumericInput();
         }

         return clicked;
      } else {
         if (clicked) {
            this.textFocus = TextInputFocus.SETTING_NUMBER;
            this.numericSetting = setting;
            this.numericText = "";
         }

         return clicked;
      }
   }

   private UiRect rangeNumberBounds(FloatRangeSetting setting, float x, float y, boolean upper) {
      float[] positions = this.rangeTextGeometry(setting, x);
      float left = upper ? positions[2] : positions[0];
      float width = upper ? positions[5] : positions[4];
      return new UiRect(left - 4.0F, y + 5.0F, width + 8.0F, 17.0F);
   }

   private boolean handleRangeNumberInput(FloatRangeSetting setting, float x, float y) {
      UiRect lower = this.rangeNumberBounds(setting, x, y, false);
      UiRect upper = this.rangeNumberBounds(setting, x, y, true);
      UiId id = this.settingId(setting);
      boolean upperClicked = this.ui.interact(id.child("max"), upper).clicked();
      boolean lowerClicked = !upperClicked && this.ui.interact(id.child("min"), lower).clicked();
      boolean clicked = lowerClicked || upperClicked;
      boolean editing = this.editingNumber(setting);
      if (editing
         && this.ui.input().wasPressed(InputKey.MOUSE_LEFT.code())
         && !lower.contains(this.mouseX, this.mouseY)
         && !upper.contains(this.mouseX, this.mouseY)) {
         this.commitNumericInput();
         return clicked;
      } else if (!clicked) {
         return editing;
      } else if (editing && this.editingUpperRange == upperClicked) {
         return true;
      } else {
         if (editing) {
            this.commitNumericInput();
         }

         this.textFocus = TextInputFocus.SETTING_NUMBER;
         this.numericSetting = setting;
         this.editingUpperRange = upperClicked;
         this.numericText = "";
         return true;
      }
   }

   private void toggleChoicePopup(ChoiceSetting setting, UiRect bounds) {
      if (this.openChoice == setting) {
         this.openChoice = null;
      } else {
         this.openChoice = setting;
         this.choiceAnchor = bounds;
         this.choiceOpenedAtNanos = System.nanoTime();
         this.choiceScroll = 0.0F;
         UiRenderer renderer = KothCombatClient.uiRenderer;
         List<CharSequence> options = this.choiceOptions();
         float width = 0.0F;

         for (CharSequence option : options) {
            width = Math.max(width, this.painter(renderer).textWidth(FontAsset.INTER, option, 11.0F));
         }

         this.minimumChoiceWidth = Math.max(38.0F, width + 20.0F);
      }
   }

   private static UiRect clippedOptionBounds(float x, float y, float width, float top, float height) {
      float first = Math.max(y, top);
      float last = Math.min(y + 28.0F, top + height);
      return last - first < 4.0F ? null : new UiRect(x, first, width, last - first);
   }

   private void handleMultiChoiceInput(MultiChoiceSetting setting, UiId id, float x, float y) {
      if (setting.isSelectionMode() && this.ui.interact(id.child("search"), new UiRect(x, y + 30.0F, 476.0F, 34.0F)).clicked()) {
         this.textFocus = TextInputFocus.MULTI_SEARCH;
         this.searchedMultiChoice = setting;
      }

      List<Entry<CharSequence, Boolean>> options = this.filteredMultiChoices(setting);
      float top = y + (setting.isSelectionMode() ? 76.0F : 33.0F);
      int count = setting.isSelectionMode() ? setting.getOptions().size() : this.filteredMultiChoices(setting).size();
      float height = Math.max(1, Math.min(6, count)) * 32.0F;
      float scroll = this.multiChoiceScroll.getOrDefault(id, 0.0F);
      boolean hovered = this.mouseX >= x && this.mouseX <= x + 476.0F && this.mouseY >= top && this.mouseY <= top + height;
      if (hovered && Math.abs(this.ui.input().verticalScroll()) > 0.0) {
         float maximum = Math.max(0.0F, options.size() * 32.0F - height);
         scroll = Math.max(0.0F, Math.min(maximum, scroll - (float)this.ui.input().verticalScroll() * 32.0F));
         this.multiChoiceScroll.put(id, scroll);
      }

      if (hovered) {
         for (int index = 0; index < options.size(); index++) {
            UiRect bounds = clippedOptionBounds(x, top + index * 32.0F - scroll, 476.0F, top, height);
            if (bounds != null) {
               CharSequence option = options.get(index).getKey();
               if (this.ui.interact(id.child("option").child(option), bounds).clicked()) {
                  setting.toggle(option);
               }
            }
         }
      }
   }

   private void handleColorPickerInput() {
      int column = this.unusedSettingColumn();
      float x = SETTING_COLUMN_X[column] + 12.0F;
      float top = this.settingColumnTop(column);
      List<ColorSetting> settings = this.visibleColorSettings();
      float squareY = DashboardLayout.optionGridBottom(top, settings.size());

      for (int index = 0; index < settings.size(); index++) {
         if (this.ui.interact("color/target/" + index, new UiRect(x + index % 2 * 244, top + 48.0F + index / 2 * 44, 232.0F, 32.0F)).clicked()) {
            this.openColorPicker = settings.get(index);
            return;
         }
      }

      Interaction square = this.ui.interact("color/sb", new UiRect(x, squareY, 476.0F, 190.0F));
      if (square.pressed() || square.held()) {
         float saturation = Math.max(0.0F, Math.min(1.0F, (this.mouseX - x) / 476.0F));
         float brightness = 1.0F - Math.max(0.0F, Math.min(1.0F, (this.mouseY - squareY) / 190.0F));
         this.setColorSaturationBrightness(saturation, brightness);
      }

      float stripsY = squareY + 204.0F;
      Interaction hue = this.ui.interact("color/hue", new UiRect(x + 31.0F, stripsY - 2.0F, 450.0F, 16.0F));
      if (hue.pressed() || hue.held()) {
         this.setColorHue(DashboardLayout.sliderValue(this.mouseX, x + 36.0F, 440.0F, 9.0F));
      }

      Interaction alpha = this.ui.interact("color/alpha", new UiRect(x + 31.0F, stripsY + 13.0F, 450.0F, 16.0F));
      if (alpha.pressed() || alpha.held()) {
         this.openColorPicker.setAlpha(Math.round(DashboardLayout.sliderValue(this.mouseX, x + 36.0F, 440.0F, 9.0F) * 255.0F));
      }

      for (int indexx = 0; indexx < COLOR_PRESETS.length; indexx++) {
         if (this.ui.interact("color/preset/" + indexx, new UiRect(x + indexx * 30 - 4.0F, squareY + 335.0F, 26.0F, 26.0F)).clicked()) {
            this.openColorPicker.setRgb(COLOR_PRESETS[indexx] & 16777215);
         }
      }
   }

   private void setColorSaturationBrightness(float saturation, float brightness) {
      int color = this.openColorPicker.getArgb();
      ColorSetting setting = this.openColorPicker;
      setting.setRgb(DashboardColorPicker.argb(DashboardColorPicker.hue(color), saturation, brightness, 1.0F) & 16777215);
   }

   private void setColorHue(float hue) {
      int color = this.openColorPicker.getArgb();
      ColorSetting setting = this.openColorPicker;
      setting.setRgb(DashboardColorPicker.argb(hue, DashboardColorPicker.saturation(color), DashboardColors.brightness(color), 1.0F) & 16777215);
   }

   private void handleRegistryPickerInput() {
      RegistryListSetting<?> setting = this.openRegistryPicker;
      this.refreshRegistryRows(setting);
      int column = this.unusedSettingColumn();
      float x = SETTING_COLUMN_X[column] + 12.0F;
      float top = this.settingColumnTop(column);
      float listTop = this.registryListTop(KothCombatClient.uiRenderer, setting, top);
      if (this.ui.interact("picker/search", new UiRect(x, top + 48.0F, 476.0F, 34.0F)).clicked()) {
         this.textFocus = TextInputFocus.PICKER_SEARCH;
      }

      if (!setting.getGroups().isEmpty()) {
         List<UiRect> rectangles = new ArrayList<>();
         this.layoutRegistryGroups(KothCombatClient.uiRenderer, setting, rectangles, x, top + 114.0F);
         setting.getGroups();

         for (int index = 0; index < rectangles.size() && index < this.registryGroupStates.size(); index++) {
            if (this.ui.interact("picker/group/" + index, rectangles.get(index)).clicked()) {
               setRegistryGroupSelected(setting, index, this.registryGroupStates.get(index) != SelectionState.ALL);
            }
         }
      }

      boolean hovered = this.mouseX >= x && this.mouseX <= x + 476.0F && this.mouseY >= listTop && this.mouseY <= listTop + 300.0F;
      if (hovered && Math.abs(this.ui.input().verticalScroll()) > 0.0) {
         float maximum = Math.max(0.0F, this.registryRows.size() * 32.0F - 300.0F);
         this.registryScroll = Math.max(0.0F, Math.min(maximum, this.registryScroll - (float)this.ui.input().verticalScroll() * 40.0F));
      }

      if (hovered) {
         for (int indexx = 0; indexx < this.registryRows.size(); indexx++) {
            float y = listTop + indexx * 32.0F - this.registryScroll;
            UiRect bounds = clippedOptionBounds(x, y, 476.0F, listTop, 300.0F);
            if (bounds != null) {
               RegistryPickerRow row = this.registryRows.get(indexx);
               if (this.ui.interact("picker/entry/" + row.id(), bounds).clicked()) {
                  setting.setIdSelected(row.id(), !setting.isIdSelected(row.id()));
               }
            }
         }
      }

      float footer = listTop + 300.0F + 16.0F;
      if (this.ui.interact("picker/clear", new UiRect(x + 476.0F - 64.0F, footer, 64.0F, 28.0F)).clicked()) {
         setting.replaceSelectedIds(List.of());
      }
   }

   private static <T> void setRegistryGroupSelected(RegistryListSetting<T> setting, int index, boolean selected) {
      setting.setGroupSelected(setting.getGroups().get(index), selected);
   }

   private void handleNamedRangesInput(NamedRangeGroupSetting setting, UiId id, float x, float y) {
      List<NamedRange> ranges = setting.getRanges();
      float top = y + 32.0F;
      float right = x + 476.0F;

      for (int index = 0; index < ranges.size(); index++) {
         NamedRange range = ranges.get(index);
         UiId rowId = id.child(range.getLabel());
         float rowY = top + this.namedRangeOffset(setting, index);
         if (this.ui.interact(rowId.child("toggle"), new UiRect(right - 40.0F, rowY + 5.5F, 30.0F, 19.0F)).clicked()) {
            setting.toggleRange(index);
         }

         if (setting.hasBounds()
            && this.ui.interact(rowId.child("chip"), this.namedRangeChipBounds(KothCombatClient.uiRenderer, setting, range, x, rowY)).clicked()) {
            boolean open = this.editedNamedRange != range;
            this.closeNamedRangeEditor(setting);
            if (open) {
               this.editedNamedRange = range;
            }

            return;
         }

         if (this.ui.interact(rowId.child("up"), new UiRect(right - 85.0F, rowY + 6.0F, 18.0F, 18.0F)).clicked()) {
            setting.moveRange(index, index - 1);
            return;
         }

         if (this.ui.interact(rowId.child("down"), new UiRect(right - 65.0F, rowY + 6.0F, 18.0F, 18.0F)).clicked()) {
            setting.moveRange(index, index + 1);
            return;
         }

         if (this.editedNamedRange == range && setting.hasBounds()) {
            this.handleNamedRangeEditorInput(setting, rowId, range, x, rowY + 30.0F);
         }

         Interaction drag = this.ui.interact(rowId, new UiRect(x, rowY, 386.0F, 30.0F));
         if (drag.pressed()) {
            this.draggedNamedRange = range;
            this.closeNamedRangeEditor(setting);
            this.namedRangeDragOffset = this.mouseY - rowY;
         }

         if (this.draggedNamedRange == range) {
            if (!drag.held()) {
               this.draggedNamedRange = null;
            } else {
               int destination = Math.round((this.draggedRangeY(top, ranges.size()) - top) / 36.0F);
               if (destination != index) {
                  setting.moveRange(index, destination);
                  return;
               }
            }
         }
      }
   }

   private void closeNamedRangeEditor(NamedRangeGroupSetting setting) {
      if (this.textFocus == TextInputFocus.SETTING_NUMBER && this.numericSetting == setting) {
         this.commitNumericInput();
      }

      this.editedNamedRange = null;
   }

   private void handleNamedRangeEditorInput(NamedRangeGroupSetting setting, UiId id, NamedRange range, float x, float y) {
      if (!this.handleNamedRangeNumberInput(setting, id, range, x + 476.0F, y)) {
         RangeBounds bounds = setting.getBounds();
         float left = x + 30.0F;
         Interaction drag = this.ui.interact(id.child("range"), new UiRect(left, y + 20.0F, 436.0F, 26.0F));
         float fraction = DashboardLayout.sliderValue(this.mouseX, left, 436.0F, 16.0F);
         if (drag.pressed()) {
            float lower = normalizedValue(range.getLower(), bounds.minimum(), bounds.maximum());
            float upper = normalizedValue(range.getUpper(), bounds.minimum(), bounds.maximum());
            this.draggingUpperNamedRange = lower == upper ? fraction >= upper : Math.abs(fraction - upper) <= Math.abs(fraction - lower);
         }

         if (drag.pressed() || drag.held()) {
            float value = sliderSettingValue(fraction, bounds.minimum(), bounds.maximum(), bounds.step());
            if (this.draggingUpperNamedRange) {
               setting.setRange(range, range.getLower(), Math.max(value, range.getLower()));
            } else {
               setting.setRange(range, Math.min(value, range.getUpper()), range.getUpper());
            }
         }

         float bandX = x + 30.0F;

         for (RangeBand band : setting.getBands()) {
            UiRect rectangle = this.rangeBandBounds(KothCombatClient.uiRenderer, band, bandX, y);
            if (this.ui.interact(id.child("preset").child(band.label()), rectangle).clicked()) {
               setting.setRange(range, band.lower(), band.upper());
            }

            bandX += rectangle.width() + 6.0F;
         }
      }
   }

   private UiRect namedRangeNumberBounds(NamedRangeGroupSetting setting, NamedRange range, float right, float y, boolean upper) {
      float[] positions = this.namedRangeTextGeometry(setting, range, right);
      float x = upper ? positions[2] : positions[0];
      float width = upper ? positions[5] : positions[4];
      return new UiRect(x - 4.0F, y + 3.0F, width + 8.0F, 17.0F);
   }

   private boolean handleNamedRangeNumberInput(NamedRangeGroupSetting setting, UiId id, NamedRange range, float right, float y) {
      UiRect lower = this.namedRangeNumberBounds(setting, range, right, y, false);
      UiRect upper = this.namedRangeNumberBounds(setting, range, right, y, true);
      boolean upperClicked = this.ui.interact(id.child("max"), upper).clicked();
      boolean lowerClicked = !upperClicked && this.ui.interact(id.child("min"), lower).clicked();
      boolean clicked = lowerClicked || upperClicked;
      boolean editing = this.editingNumber(setting) && this.numericNamedRange == range;
      if (editing
         && this.ui.input().wasPressed(InputKey.MOUSE_LEFT.code())
         && !lower.contains(this.mouseX, this.mouseY)
         && !upper.contains(this.mouseX, this.mouseY)) {
         this.commitNumericInput();
         return clicked;
      } else if (!clicked) {
         return editing;
      } else if (editing && this.editingUpperRange == upperClicked) {
         return true;
      } else {
         if (this.textFocus == TextInputFocus.SETTING_NUMBER) {
            this.commitNumericInput();
         }

         this.textFocus = TextInputFocus.SETTING_NUMBER;
         this.numericSetting = setting;
         this.numericNamedRange = range;
         this.editingUpperRange = upperClicked;
         this.numericText = "";
         return true;
      }
   }

   private void handleFriendsInput() {
      if (this.ui.input().wasPressed(InputKey.MOUSE_LEFT.code())) {
         if (this.textFocus == TextInputFocus.FRIEND_SEARCH && !this.rawContainsPointer(1606.0F, 58.0F, 260.0F, 34.0F)) {
            this.textFocus = TextInputFocus.NONE;
         }

         if (this.textFocus == TextInputFocus.FRIEND_NAME && !this.rawContainsPointer(354.0F, 112.0F, 380.0F, 37.0F)) {
            this.textFocus = TextInputFocus.NONE;
         }
      }

      if (this.ui.interact("friends/search", new UiRect(1606.0F, 58.0F, 260.0F, 34.0F)).clicked()) {
         this.textFocus = TextInputFocus.FRIEND_SEARCH;
      }

      if (this.ui.interact("friends/name", new UiRect(354.0F, 112.0F, 380.0F, 37.0F)).clicked()) {
         this.textFocus = TextInputFocus.FRIEND_NAME;
      }

      if (this.ui.interact("friends/add", new UiRect(742.0F, 112.0F, 86.0F, 37.0F)).clicked()) {
         this.addFriend();
      }

      List<String> friends = this.filteredFriends();
      int count = Math.min(friends.size(), 12);

      for (int index = 0; index < count; index++) {
         String name = friends.get(index);
         float x = 354 + index % 4 * 383;
         float y = 171 + index / 4 * 96;
         if (this.ui.interact("friends/" + name + "/remove", new UiRect(x + 281.0F, y + 24.0F, 70.0F, 31.0F)).clicked()) {
            if (KothCombatClient.friendManager != null) {
               KothCombatClient.friendManager.remove(name);
            }

            return;
         }
      }
   }

   private boolean handleContextMenuInput() {
      if (this.contextMenuCardId == null) {
         return false;
      } else {
         ConfigCard card = this.page == DashboardPage.CONFIGS ? this.findConfig(this.contextMenuCardId) : null;
         if (card == null) {
            this.closeContextMenu();
            return false;
         } else {
            UiRect bounds = this.configContextMenuBounds(card);
            if (!bounds.contains(this.mouseX, this.mouseY)) {
               if (this.ui.input().wasPressed(InputKey.MOUSE_LEFT.code())) {
                  this.closeContextMenu();
               }

               return true;
            } else {
               List<ConfigMenuAction> actions = this.configRules().menuActions(card);

               for (int index = 0; index < actions.size(); index++) {
                  ConfigMenuAction action = actions.get(index);
                  UiRect row = new UiRect(bounds.x() + 4.0F, bounds.y() + 4.0F + index * 30.0F, bounds.width() - 8.0F, 30.0F);
                  if (this.ui.interact("configs/menu/" + action.name(), row).clicked()) {
                     switch (action) {
                        case EDIT:
                           this.closeContextMenu();
                           this.openConfigModal(ConfigModalMode.EDIT, card);
                           break;
                        case ADD_COPY:
                           this.closeContextMenu();
                           this.openConfigModal(ConfigModalMode.COPY, card);
                           break;
                        case PUBLISH:
                           this.closeContextMenu();
                           this.openConfigModal(ConfigModalMode.PUBLISH, card);
                           break;
                        case UPDATE_PUBLIC:
                           this.closeContextMenu();
                           this.openConfigModal(ConfigModalMode.UPDATE, card);
                           break;
                        case GET_UPDATE:
                           if (this.confirmConfigAction(card.id + "/menu/" + action.name())) {
                              this.closeContextMenu();
                              this.applyConfigUpdate(card);
                           }
                           break;
                        case UNPUBLISH:
                           if (this.confirmConfigAction(card.id + "/menu/" + action.name())) {
                              this.closeContextMenu();
                              this.unpublishConfig(card.publishedId);
                           }
                           break;
                        case DELETE:
                           if (this.confirmConfigAction(card.id + "/menu/" + action.name())) {
                              this.closeContextMenu();
                              this.deleteConfig(card);
                           }
                     }

                     return true;
                  }
               }

               return true;
            }
         }
      }
   }

   private boolean confirmConfigAction(String id) {
      if (this.isConfirmationActive(id)) {
         this.pendingConfirmationId = null;
         return true;
      } else {
         this.pendingConfirmationId = id;
         this.confirmationStartedAtMillis = System.currentTimeMillis();
         return false;
      }
   }

   private void openConfigModal(ConfigModalMode mode, ConfigCard card) {
      this.modalMode = mode;
      this.modalCard = card;
      this.modalOpen = true;
      this.modalOpenedAtNanos = System.nanoTime();
      this.textFocus = TextInputFocus.MODAL_NAME;
      ConfigCard details = mode == ConfigModalMode.UPDATE && this.findConfig(card.publishedId) != null ? this.findConfig(card.publishedId) : card;
      this.modalName = details == null ? "" : (mode == ConfigModalMode.COPY ? this.uniqueCopyName(details.name) : details.name);
      this.modalDescription = details == null ? "" : details.description;
      this.modalGhost = details == null || !"RAGE".equalsIgnoreCase(details.type);
   }

   private String uniqueCopyName(String name) {
      String candidate = name;
      int suffix = 2;

      while (this.configRules().localNameExists(candidate)) {
         candidate = name + " (" + suffix++ + ")";
      }

      return candidate;
   }

   private UiRect animatedModalBounds() {
      float progress = this.modalProgress();
      float scale = 0.98F + 0.02F * progress;
      float slide = 8.0F * (1.0F - progress);
      return new UiRect(960.0F - 280.0F * scale, 540.0F - 229.0F * scale + slide, 560.0F * scale, 459.0F * scale);
   }

   private void handleModalInput() {
      UiRect modal = new UiRect(680.0F, 311.0F, 560.0F, 459.0F);
      if (this.ui.input().wasPressed(InputKey.MOUSE_LEFT.code()) && !this.animatedModalBounds().contains(this.mouseX, this.mouseY)) {
         this.closeConfigModal();
      } else if (!(this.modalProgress() < 0.65F)) {
         this.ui.pushClip(modal);
         boolean onName = new UiRect(704.0F, 438.0F, 512.0F, 40.0F).contains(this.mouseX, this.mouseY);
         boolean onDescription = new UiRect(704.0F, 602.0F, 512.0F, 76.0F).contains(this.mouseX, this.mouseY);
         if (this.ui.input().wasPressed(InputKey.MOUSE_LEFT.code()) && !onName && !onDescription) {
            this.textFocus = TextInputFocus.NONE;
         }

         if (this.ui.interact("modal/close", new UiRect(1186.0F, 340.0F, 30.0F, 30.0F)).clicked()
            || this.ui.interact("modal/cancel", new UiRect(1039.0F, 715.0F, 79.0F, 35.0F)).clicked()) {
            this.closeConfigModal();
         } else if (this.ui.interact("modal/commit", new UiRect(1130.0F, 715.0F, 86.0F, 35.0F)).clicked()) {
            this.commitConfigModal();
         } else if (this.ui.interact("modal/name", new UiRect(704.0F, 438.0F, 512.0F, 40.0F)).clicked()) {
            this.textFocus = TextInputFocus.MODAL_NAME;
         } else if (this.ui.interact("modal/type/ghost", new UiRect(704.0F, 518.0F, 251.0F, 44.0F)).clicked()) {
            this.modalGhost = true;
         } else if (this.ui.interact("modal/type/rage", new UiRect(965.0F, 518.0F, 251.0F, 44.0F)).clicked()) {
            this.modalGhost = false;
         } else if (this.ui.interact("modal/description", new UiRect(704.0F, 602.0F, 512.0F, 76.0F)).clicked()) {
            this.textFocus = TextInputFocus.MODAL_DESCRIPTION;
         }

         this.ui.popClip();
      }
   }

   private void applyConfigUpdate(ConfigCard card) {
      if (KothCombatClient.ModuleConfig != null) {
         StoreMeta updated = KothCombatClient.ModuleConfig.selectAndApplyPreferred(card.id, card.sourceId);
         if (updated != null) {
            this.acceptSelectedConfig(updated.id());
         }
      }
   }

   private void acceptSelectedConfig(String id) {
      this.activeConfigId = id;

      for (ConfigCard card : this.configCards) {
         card.selected = card.id.equals(this.activeConfigId);
      }

      this.refreshData();
   }

   private void unpublishConfig(String id) {
      if (KothCombatClient.ModuleConfig != null && KothCombatClient.ModuleConfig.delete(id)) {
         this.requestRefresh();
      }
   }

   private void deleteConfig(ConfigCard card) {
      if (KothCombatClient.ModuleConfig != null && KothCombatClient.ModuleConfig.deleteById(card.id)) {
         this.configCards.remove(card);
         if (card.selected) {
            this.refreshData();
         }

         this.requestRefresh();
      }
   }

   private void commitConfigModal() {
      String name = this.modalName.trim().isEmpty() ? "untitled config" : this.modalName.trim();
      String type = this.modalGhost ? "GHOST" : "RAGE";
      ConfigCard card = this.modalCard;
      if (KothCombatClient.ModuleConfig != null) {
         switch (this.modalMode) {
            case NEW:
               StoreMeta created = KothCombatClient.ModuleConfig.create(name, this.modalDescription, type);
               if (created != null) {
                  this.activeConfigId = created.id();
               }
               break;
            case EDIT:
               StoreMeta edited = card == null ? null : KothCombatClient.ModuleConfig.updatePrivate(card.id, name, this.modalDescription, type, card.selected);
               if (edited != null && card.selected) {
                  this.activeConfigId = edited.id();
               }
               break;
            case COPY:
               StoreMeta copy = card == null ? null : KothCombatClient.ModuleConfig.updateMetadataAndApply(card.id, name, this.modalDescription, type);
               if (copy != null) {
                  this.acceptSelectedConfig(copy.id());
               }
               break;
            case PUBLISH:
            case UPDATE:
               if (card != null) {
                  KothCombatClient.ModuleConfig.updatePublic(card.id, name, this.modalDescription, type, card.selected);
               }
         }
      }

      this.requestRefresh();
      this.closeConfigModal();
   }

   private void loadConfig(String id, String name) {
      if (KothCombatClient.ModuleConfig != null) {
         StoreMeta selected = KothCombatClient.ModuleConfig.selectById(id);
         if (selected != null) {
            this.activeConfigId = selected.id();

            for (ConfigCard card : this.configCards) {
               card.selected = card.id.equals(this.activeConfigId);
            }

            this.refreshData();
            this.requestRefresh();
         }
      }
   }

   private void saveConfig(ConfigCard card) {
      if (KothCombatClient.ModuleConfig != null && KothCombatClient.ModuleConfig.updatePrivate(card.id, card.name, card.description, card.type, true) != null) {
         this.showConfigStatus(card.id, "Saved");
         this.requestRefresh();
      }
   }

   private void performConfigAction(ConfigCard card, ConfigPrimaryAction action) {
      switch (action) {
         case LOAD:
         case LOAD_OWN:
         case ADD:
            this.loadConfig(card.id, card.name);
            break;
         case LOAD_COPY:
            ConfigCard copy = this.configRules().firstCopy(card);
            if (copy != null) {
               this.loadConfig(copy.id, copy.name);
            }
            break;
         case SHOW_COPIES:
            this.selectConfigBrowseMode(false);
            this.copiesSourceId = card.id;
            this.copiesSourceName = card.name;
            this.configScroll = 0.0F;
            break;
         case SAVE:
            this.saveConfig(card);
            break;
         case GET_UPDATE:
            if (!this.confirmConfigAction(card.id + "/" + action.name())) {
               return;
            }

            ConfigCard copy2 = card.publicVisibility ? this.configRules().firstCopy(card) : card;
            if (copy2 != null) {
               this.applyConfigUpdate(copy2);
            }
            break;
         case UNPUBLISH:
            if (this.confirmConfigAction(card.id + "/" + action.name())) {
               this.unpublishConfig(card.id);
            }
      }
   }

   private void selectConfigBrowseMode(boolean browse) {
      this.copiesSourceId = null;
      if (this.browsePublicConfigs != browse) {
         this.browsePublicConfigs = browse;
         this.configScroll = 0.0F;
         this.pendingConfirmationId = null;
      }
   }

   private void handleConfigsInput() {
      if (this.textFocus == TextInputFocus.CONFIG_SEARCH
         && this.ui.input().wasPressed(InputKey.MOUSE_LEFT.code())
         && !new UiRect(1606.0F, 58.0F, 260.0F, 34.0F).contains(this.mouseX, this.mouseY)) {
         this.textFocus = TextInputFocus.NONE;
      }

      if (this.ui.interact("configs/yours", new UiRect(354.0F, 112.0F, 110.0F, 37.0F)).clicked()) {
         this.selectConfigBrowseMode(false);
      }

      if (configsAvailable() && this.ui.interact("configs/browse", new UiRect(464.0F, 112.0F, 80.0F, 37.0F)).clicked()) {
         this.selectConfigBrowseMode(true);
      }

      if (this.ui.interact("configs/search", new UiRect(1606.0F, 58.0F, 260.0F, 34.0F)).clicked()) {
         this.textFocus = TextInputFocus.CONFIG_SEARCH;
      }

      if (this.copiesSourceId != null && this.ui.interact("configs/source-filter", new UiRect(556.0F, 112.0F, this.copiesFilterWidth, 37.0F)).clicked()) {
         this.copiesSourceId = null;
         this.configScroll = 0.0F;
      }

      List<ConfigCard> cards = this.filteredConfigs();
      UiRect viewport = new UiRect(330.0F, 157.0F, 1560.0F, 885.0F);
      if (viewport.contains(this.mouseX, this.mouseY) && Math.abs(this.ui.input().verticalScroll()) > 0.0) {
         float maximum = this.maximumConfigScroll(cards.size());
         this.configScroll = Math.max(0.0F, Math.min(maximum, this.configScroll - (float)this.ui.input().verticalScroll() * 60.0F));
      }

      boolean overConfirmation = false;
      this.ui.pushClip(viewport);

      for (int index = 0; index < cards.size(); index++) {
         float x = 354 + index % 3 * 509;
         float y = this.configCardY(index);
         if (configCardVisible(y)) {
            ConfigCard card = cards.get(index);
            ConfigPrimaryAction pending = this.secondaryConfigAction(card);
            overConfirmation |= pending != null
               && this.isConfirmationActive(card.id + "/" + pending.name())
               && ConfigCardLayout.secondaryButton(x, y, pending).contains(this.mouseX, this.mouseY);
            if (this.configRules().hasLocalLoadTarget(card)
               && this.ui.interact("configs/" + card.id + "/more", DashboardLayout.configMenuButton(x, y)).clicked()) {
               this.openContextMenu(card, DashboardLayout.configMenuButton(x, y));
               this.ui.popClip();
               return;
            }

            ConfigPrimaryAction primary = this.configRules().primaryAction(card);
            ConfigPrimaryAction secondary = this.secondaryConfigAction(card);
            if (this.ui.interact("configs/" + card.id + "/primary", ConfigCardLayout.primaryButton(x, y, secondary)).clicked()) {
               this.performConfigAction(card, primary);
               this.ui.popClip();
               return;
            }

            if (secondary != null && this.ui.interact("configs/" + card.id + "/secondary", ConfigCardLayout.secondaryButton(x, y, secondary)).clicked()) {
               this.performConfigAction(card, secondary);
               this.ui.popClip();
               return;
            }
         }
      }

      if (this.canShowNewConfigCard()) {
         int indexx = cards.size();
         float y = this.configCardY(indexx);
         if (configCardVisible(y) && this.ui.interact("configs/new", new UiRect(354 + indexx % 3 * 509, this.configCardY(indexx), 493.0F, 144.0F)).clicked()) {
            this.openConfigModal(ConfigModalMode.NEW, null);
         }
      }

      this.ui.popClip();
      if (!overConfirmation && this.ui.input().wasPressed(InputKey.MOUSE_LEFT.code())) {
         this.pendingConfirmationId = null;
      }
   }

   private void handleModuleInput() {
      UiRect header = new UiRect(330.0F, 30.0F, 1560.0F, 52.0F);
      if (this.textFocus == TextInputFocus.MODULE_SEARCH
         && this.ui.input().wasPressed(InputKey.MOUSE_LEFT.code())
         && !header.contains(this.mouseX, this.mouseY)) {
         this.textFocus = TextInputFocus.NONE;
      }

      if (this.ui.interact("Module/search", header).clicked()) {
         this.textFocus = TextInputFocus.MODULE_SEARCH;
      }

      if (this.selectedFeature != null) {
         this.handleFeatureBindingInput(this.selectedFeature);
         this.processSettingsInput();
      }
   }

   private void handleOverlayInput() {
      List<Module> overlays = NameRegistry.overlays();

      for (int index = 0; index < overlays.size(); index++) {
         Module Module = overlays.get(index);
         UiRect card = DashboardLayout.moduleCard(index);
         UiRect toggle = new UiRect(card.x() + card.width() - 44.0F, card.y() + 22.0F, 30.0F, 19.0F);
         if (this.ui.interact("overlays/" + NameRegistry.id(Module) + "/toggle", toggle).clicked()) {
            Module.toggle();
            return;
         }

         if (this.ui.input().wasPressed(InputKey.MOUSE_RIGHT.code()) && card.contains(this.mouseX, this.mouseY)) {
            this.selectedOverlay = this.selectedOverlay == Module ? null : Module;
            this.openColorPicker = null;
            this.openRegistryPicker = null;
            this.textFocus = TextInputFocus.NONE;
            return;
         }
      }

      if (this.selectedOverlay != null) {
         this.processSettingsInput();
      }
   }

   private void handleFeatureBindingInput(Module Module) {
      if (Module.isKeybindable()) {
         String id = NameRegistry.id(Module);
         if (this.ui.interact(id + "/toggle", new UiRect(788.0F, 158.0F, 30.0F, 19.0F)).clicked()) {
            Module.toggle();
         }

         float width = this.featureBindWidths.getOrDefault(Module, 36.0F);
         if (this.ui.interact(id + "/bind", new UiRect(753.0F - width, 189.5F, width, 27.0F)).clicked()) {
            this.bindingFeature = Module;
            this.bindingSetting = null;
            this.capturingBind = true;
            this.textFocus = TextInputFocus.NONE;
         }

         if (this.ui.interact(id + "/bind-mode/toggle", new UiRect(761.0F, 189.0F, 28.0F, 28.0F)).clicked()) {
            NameRegistry.setBindMode(Module, BindMode.TOGGLE);
         }

         if (this.ui.interact(id + "/bind-mode/hold", new UiRect(790.0F, 189.0F, 28.0F, 28.0F)).clicked()) {
            NameRegistry.setBindMode(Module, BindMode.HOLD);
         }

         if (this.ui.interact(id + "/visible", new UiRect(788.0F, 230.0F, 30.0F, 19.0F)).clicked()) {
            Module.setVisible(!Module.isVisible());
         }
      }
   }

   private void addFriend() {
      String name = this.friendName.trim();
      if (!name.isEmpty() && KothCombatClient.friendManager != null) {
         KothCombatClient.friendManager.add(name);
         this.friendName = "";
      }
   }

   public void mouseMoved(double x, double y) {
      this.mouseX = this.inputX((float)x);
      this.mouseY = this.inputY((float)y);
      InputState input = this.ui.input();
      float screenY = this.canvas.toScreenY(this.mouseY);
      float screenX = this.canvas.toScreenX(this.mouseX);
      input.setPointer(screenX, screenY);
   }

   public boolean mouseClicked(double x, double y, int button) {
      this.mouseMoved(x, y);
      this.ui.input().setDown(button, true);
      return this.capturesOverlayInput() || this.modalOpen || this.canvas.contains(this.mouseX, this.mouseY);
   }

   public boolean mouseReleased(double x, double y, int button) {
      this.mouseMoved(x, y);
      this.ui.input().setDown(button, false);
      return this.capturesOverlayInput() || this.modalOpen || this.canvas.contains(this.mouseX, this.mouseY);
   }

   public boolean mouseDragged(double x, double y, int button) {
      this.mouseMoved(x, y);
      return this.ui.input().isDown(button);
   }

   public boolean mouseScrolled(double x, double y, double verticalAmount) {
      this.mouseMoved(x, y);
      this.ui.input().addScroll(0.0, verticalAmount);
      return this.capturesOverlayInput() || this.modalOpen || this.canvas.contains(this.mouseX, this.mouseY);
   }

   public boolean keyPressed(int key, int scanCode, int modifiers) {
      this.ui.input().addKeyEvent(key, scanCode, modifiers);
      return true;
   }

   public boolean charTyped(int character) {
      this.ui.input().addCharacter(character);
      return true;
   }

   private void closeConfigModal() {
      this.modalOpen = false;
      this.modalCard = null;
      this.textFocus = TextInputFocus.NONE;
   }

   private void closeContextMenu() {
      this.contextMenuCardId = null;
      this.pendingConfirmationId = null;
   }

   private void showConfigStatus(String id, String message) {
      this.statusConfigId = id;
      this.statusMessage = message;
      this.statusStartedAtMillis = System.currentTimeMillis();
   }

   private void openContextMenu(ConfigCard card, UiRect anchor) {
      this.contextMenuCardId = card.id;
      this.contextMenuAnchor = anchor;
      this.contextMenuOpenedAtNanos = System.nanoTime();
      this.pendingConfirmationId = null;
   }

   private void preloadIcon(float scale, DashboardIcon icon, float width, float height) {
      this.svgTextures.getOrSchedule(icon.path, Math.max(1, Math.round(width * scale)), Math.max(1, Math.round(height * scale)), icon.colorMode);
   }
}
