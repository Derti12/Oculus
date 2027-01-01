package derti.oculus;

import derti.oculus.api.OculusNpcApi;
import derti.oculus.app.AppContext;
import derti.oculus.app.AppRegistry;
import derti.oculus.applications.bank.BankApp;
import derti.oculus.applications.bank.BankManager;
import derti.oculus.applications.bank.ChatPrompt;
import derti.oculus.applications.contracts.BoardManager;
import derti.oculus.applications.contracts.ContractManager;
import derti.oculus.applications.contracts.ContractsApp;
import derti.oculus.applications.core.CoreApp;
import derti.oculus.applications.core.FirmwareManager;
import derti.oculus.applications.core.GlitchManager;
import derti.oculus.applications.dossier.DossierManager;
import derti.oculus.applications.dossier.NoticeManager;
import derti.oculus.applications.guard.GuardItems;
import derti.oculus.applications.guard.GuardManager;
import derti.oculus.applications.heat.HeatManager;
import derti.oculus.applications.lumy.LumyApp;
import derti.oculus.applications.lumy.LumyMoods;
import derti.oculus.applications.map.MapApp;
import derti.oculus.applications.map.MapChat;
import derti.oculus.applications.map.MapManager;
import derti.oculus.applications.map.RouteTracker;
import derti.oculus.applications.mycelium.MyceliumItems;
import derti.oculus.applications.mycelium.MyceliumManager;
import derti.oculus.applications.npc.NpcApi;
import derti.oculus.applications.npc.NpcEditor;
import derti.oculus.applications.npc.DreamManager;
import derti.oculus.applications.npc.PlusManager;
import derti.oculus.applications.npc.ShadowManager;
import derti.oculus.applications.npc.NpcManager;
import derti.oculus.applications.npc.Skins;
import derti.oculus.applications.npc.SkinLibrary;
import derti.oculus.applications.npc.Workshop;
import derti.oculus.applications.radar.LocatorBarManager;
import derti.oculus.applications.radar.RadarApp;
import derti.oculus.applications.virus.MechanicManager;
import derti.oculus.applications.virus.VirusManager;
import derti.oculus.hud.ActionBar;
import derti.oculus.hud.PackHost;
import derti.oculus.hud.ResourcePackTracker;
import derti.oculus.applications.notes.NotesApp;
import derti.oculus.applications.notes.NotesChat;
import derti.oculus.applications.notes.NotesEditor;
import derti.oculus.applications.notes.NotesFormat;
import derti.oculus.applications.notes.NotesManager;
import derti.oculus.applications.notes.UnreadNotifier;
import derti.oculus.commands.BackupSubCommand;
import derti.oculus.commands.BankCommand;
import derti.oculus.commands.BoardSubCommand;
import derti.oculus.commands.ContractSubCommand;
import derti.oculus.commands.DoctorSubCommand;
import derti.oculus.commands.DossierSubCommand;
import derti.oculus.commands.ImplantSubCommand;
import derti.oculus.commands.MechanicSubCommand;
import derti.oculus.commands.MyceliumCommand;
import derti.oculus.commands.MyceliumSubCommand;
import derti.oculus.commands.NetherHeatCommand;
import derti.oculus.commands.NotesSubCommand;
import derti.oculus.commands.NpcSubCommand;
import derti.oculus.commands.OculusCommand;
import derti.oculus.commands.OwnNpcCommand;
import derti.oculus.commands.PlayerTargets;
import derti.oculus.commands.RadarCommand;
import derti.oculus.commands.ReloadSubCommand;
import derti.oculus.commands.RouteSubCommand;
import derti.oculus.commands.VirusSubCommand;
import derti.oculus.config.ConfigManager;
import derti.oculus.config.Messages;
import derti.oculus.gui.GuiManager;
import derti.oculus.gui.ItemFactory;
import derti.oculus.implant.AccessGuard;
import derti.oculus.implant.ImplantActivation;
import derti.oculus.implant.ImplantManager;
import derti.oculus.listeners.InventoryListener;
import derti.oculus.listeners.PlayerListener;
import derti.oculus.storage.AsyncFileWriter;
import derti.oculus.storage.BackupManager;
import derti.oculus.storage.BoardStorage;
import derti.oculus.storage.ContractStorage;
import derti.oculus.storage.HeatStorage;
import derti.oculus.storage.MyceliumStorage;
import derti.oculus.storage.NoteDraftStorage;
import derti.oculus.storage.NotesStorage;
import derti.oculus.storage.NpcStorage;
import derti.oculus.storage.PlayerStorage;
import derti.oculus.storage.RouteStorage;
import derti.oculus.storage.ScanStorage;
import java.util.List;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Plugin entry point. Only wires services together and drives their lifecycle;
 * all behaviour lives in the dedicated packages.
 */
public final class Oculus extends JavaPlugin {

    private ConfigManager configManager;
    private AsyncFileWriter fileWriter;
    private PlayerStorage playerStorage;
    private GuiManager guiManager;
    private ImplantActivation implantActivation;
    private RouteTracker routeTracker;
    private LocatorBarManager locatorBarManager;
    private GlitchManager glitchManager;
    private PackHost packHost;
    private BankManager bankManager;
    private DossierManager dossierManager;
    private NoticeManager noticeManager;
    private GuardManager guardManager;
    private MyceliumManager myceliumManager;
    private BoardManager boardManager;
    private NpcManager npcManager;
    private DreamManager dreamManager;
    private ShadowManager shadowManager;
    private PlusManager plusManager;
    private BackupManager backupManager;

    @Override
    public void onEnable() {
        configManager = new ConfigManager(this);
        configManager.load();
        ActionBar actionBar = new ActionBar();
        Messages messages = new Messages(configManager, actionBar);

        fileWriter = new AsyncFileWriter(getLogger());
        playerStorage = new PlayerStorage(this, fileWriter);
        playerStorage.load();
        playerStorage.startAutosave(configManager.settings().autosaveIntervalSeconds());

        ImplantManager implantManager = new ImplantManager(playerStorage);
        AccessGuard accessGuard = new AccessGuard(implantManager, messages, configManager);
        AppRegistry appRegistry = new AppRegistry();
        ItemFactory itemFactory = new ItemFactory(configManager);

        ResourcePackTracker packTracker = new ResourcePackTracker(configManager);
        guiManager = new GuiManager(this, configManager, messages, itemFactory, appRegistry, accessGuard, implantManager,
                packTracker, playerStorage);
        implantActivation = new ImplantActivation(this, configManager, messages, implantManager, packTracker);
        PlayerTargets playerTargets = new PlayerTargets(getServer());

        // Applications. Each one is a self-contained module; the main menu picks them up by id.
        NotesManager notesManager = new NotesManager(new NotesStorage(getDataFolder(), fileWriter, getLogger()));
        notesManager.load();
        NotesFormat notesFormat = new NotesFormat(configManager);
        NotesChat notesChat = new NotesChat(messages, notesFormat);
        NotesApp notesApp = new NotesApp(notesManager, notesFormat, notesChat, guiManager, playerStorage);
        NotesEditor notesEditor = new NotesEditor(notesManager, notesFormat, notesChat, messages,
                new NoteDraftStorage(getDataFolder(), fileWriter, getLogger()));
        notesEditor.load();
        LumyApp lumyApp = new LumyApp(configManager, accessGuard, playerStorage, packTracker, actionBar);
        FirmwareManager firmwareManager = new FirmwareManager(configManager, playerStorage);
        glitchManager = new GlitchManager(this, configManager, accessGuard, playerStorage, packTracker, guiManager,
                firmwareManager, lumyApp, actionBar);
        VirusManager virusManager = new VirusManager(this, configManager, messages, accessGuard, implantManager,
                playerStorage, packTracker, guiManager, glitchManager, lumyApp);
        MechanicManager mechanicManager = new MechanicManager(this, configManager, messages, playerStorage, virusManager,
                guiManager);
        bankManager = new BankManager(this, configManager, messages, playerTargets);
        ChatPrompt chatPrompt = new ChatPrompt(this, configManager, messages);
        BankApp bankApp = new BankApp(guiManager, bankManager, chatPrompt);
        myceliumManager = new MyceliumManager(this, configManager, messages, playerStorage, implantManager,
                virusManager, guiManager, packTracker, actionBar, chatPrompt, new MyceliumItems(this, configManager),
                new MyceliumStorage(getDataPath(), fileWriter, getLogger()));
        virusManager.onCleaned(myceliumManager::implantCleaned);
        myceliumManager.onSymptom(player -> lumyApp.react(player, "mycelium"));
        glitchManager.disturbed(myceliumManager::disturbs);
        guiManager.overgrowth(myceliumManager);
        dossierManager = new DossierManager(this, configManager, messages, playerStorage,
                new ScanStorage(getDataPath(), fileWriter, getLogger()), implantManager, accessGuard, firmwareManager,
                virusManager, mechanicManager, guiManager, bankApp, chatPrompt);
        noticeManager = new NoticeManager(this, configManager, guiManager);
        implantActivation.onFinished(player -> noticeManager.show(player, "activated"));
        virusManager.onCured(player -> npcManager.afterTalk(player, () -> noticeManager.show(player, "cured")));
        HeatManager heatManager = new HeatManager(this, configManager, messages, accessGuard, guiManager, noticeManager,
                actionBar, new HeatStorage(getDataPath(), fileWriter, getLogger()));
        packHost = new PackHost(this, configManager);
        SkinLibrary skins = new SkinLibrary(this, packHost);
        guardManager = new GuardManager(this, configManager, messages, new GuardItems(this, configManager));
        Workshop workshop = new Workshop(configManager, playerStorage, implantManager, virusManager, firmwareManager, bankManager,
                myceliumManager, guiManager);
        workshop.onUpgrade(player -> npcManager.afterTalk(player, () -> lumyApp.react(player, "upgrade")));
        workshop.onRemoval(implantActivation::cancel);
        npcManager = new NpcManager(this, configManager, messages, new NpcStorage(getDataPath(), fileWriter, getLogger()), workshop,
                implantActivation, packTracker, skins, actionBar, guardManager);
        myceliumManager.mechanic(npcManager::wayToMechanic);
        myceliumManager.onWarning(player -> {
            if (!npcManager.talks(player)) { // otherwise the message has to do
                noticeManager.show(player, "malfunction");
                glitchManager.burst(player, true);
            }
        });
        dreamManager = new DreamManager(this, configManager, myceliumManager, implantManager, npcManager, packTracker, skins, actionBar, guardManager);
        shadowManager = new ShadowManager(this, configManager, myceliumManager, implantManager, npcManager, dreamManager, packTracker,
                guardManager, lumyApp::say);
        plusManager = new PlusManager(this, configManager, guiManager, implantManager, npcManager, packTracker, skins, actionBar, guardManager);
        guiManager.projector(plusManager);
        CoreApp coreApp = new CoreApp(guiManager, firmwareManager, virusManager, mechanicManager, playerStorage, lumyApp,
                dossierManager);
        // CORE always starts: that is where an infected player reads the diagnosis and calls for help.
        guiManager.launchGuard((appId, player) -> !appId.equals(CoreApp.ID) && virusManager.blocksLaunch(player));
        guiManager.onSideButton("home", guiManager::openMainMenu);
        guiManager.onSideButton("theme", coreApp::openThemes);
        guiManager.onSideButton("lumy", player -> lumyApp.launch(new AppContext(player, guiManager)));
        LumyMoods lumyMoods = new LumyMoods(this, configManager, playerStorage, lumyApp);
        UnreadNotifier unreadNotifier = new UnreadNotifier(this, configManager, messages, accessGuard, notesApp);
        MapManager mapManager = new MapManager(new RouteStorage(getDataFolder(), fileWriter, getLogger()));
        mapManager.load();
        routeTracker = new RouteTracker(this, configManager, messages, mapManager, playerStorage, accessGuard,
                packTracker, actionBar);
        routeTracker.garbled(virusManager::garbles);
        ContractManager contractManager = new ContractManager(this, configManager, messages,
                new ContractStorage(getDataFolder(), fileWriter, getLogger()), routeTracker, accessGuard, lumyApp);
        contractManager.load();
        ContractsApp contractsApp = new ContractsApp(contractManager, guiManager);
        boardManager = new BoardManager(this, configManager, new BoardStorage(getDataPath(), fileWriter, getLogger()),
                contractManager, contractsApp, packTracker);
        MapApp mapApp = new MapApp(mapManager, routeTracker, guiManager);
        locatorBarManager = new LocatorBarManager(this, configManager, playerStorage, messages, routeTracker, accessGuard);

        backupManager = new BackupManager(this, configManager, playerStorage, fileWriter);

        appRegistry.register(bankApp);
        appRegistry.register(notesApp);
        appRegistry.register(lumyApp);
        appRegistry.register(mapApp);
        RadarApp radarApp = new RadarApp(locatorBarManager, guiManager);
        appRegistry.register(radarApp);
        appRegistry.register(contractsApp);
        appRegistry.register(coreApp);

        getServer().getPluginManager().registerEvents(new InventoryListener(guiManager), this);
        getServer().getPluginManager().registerEvents(
                new PlayerListener(implantManager, implantActivation, configManager, playerTargets), this);
        getServer().getPluginManager().registerEvents(lumyApp, this);
        getServer().getPluginManager().registerEvents(routeTracker, this);
        getServer().getPluginManager().registerEvents(locatorBarManager, this);
        getServer().getPluginManager().registerEvents(packTracker, this);
        for (Listener listener : List.of(glitchManager, virusManager, mechanicManager, lumyMoods, unreadNotifier,
                contractManager, packHost, bankManager, chatPrompt, dossierManager, noticeManager, boardManager,
                heatManager, guardManager, guardManager.items(), npcManager, myceliumManager, dreamManager, shadowManager, plusManager)) {
            getServer().getPluginManager().registerEvents(listener, this);
        }

        OculusCommand command = new OculusCommand(guiManager, messages, player -> {
            boolean grown = !implantManager.hasImplant(player.getUniqueId()) && myceliumManager.hasInterface(player);
            if (grown) {
                myceliumManager.open(player);
            }
            return grown;
        }, List.of(
                new ReloadSubCommand(this, messages),
                new ImplantSubCommand(implantManager, implantActivation, guiManager, messages, configManager, playerTargets,
                        firmwareManager, virusManager, dreamManager),
                new VirusSubCommand(virusManager, implantManager, messages, playerTargets),
                new MyceliumSubCommand(myceliumManager, messages, playerTargets, dreamManager, shadowManager),
                new MechanicSubCommand(mechanicManager, messages, playerTargets),
                new ContractSubCommand(contractsApp, contractManager, messages),
                new BoardSubCommand(boardManager, messages),
                new NpcSubCommand(npcManager, messages),
                new DossierSubCommand(dossierManager, messages, playerTargets),
                new BackupSubCommand(backupManager, messages),
                new DoctorSubCommand(this, configManager, messages, packTracker, packHost, bankManager, fileWriter,
                        backupManager),
                new NotesSubCommand(notesApp, notesEditor, accessGuard, messages, configManager),
                new RouteSubCommand(mapManager, routeTracker, mapApp, new MapChat(messages), accessGuard, messages, configManager)
        ));
        command.register(this);
        new RadarCommand(locatorBarManager, radarApp, messages, playerTargets, accessGuard).register(this);
        Skins skinSearch = new Skins(this, skins);
        NpcEditor npcEditor = new NpcEditor(this, npcManager, skinSearch, messages);
        npcManager.onEdit(npcEditor::open);
        new OwnNpcCommand(npcManager, npcEditor, skinSearch, messages, myceliumManager).register(this);
        new BankCommand(bankApp, messages, playerTargets, configManager).register(this);

        new MyceliumCommand(myceliumManager).register(this);
        new NetherHeatCommand(heatManager, messages).register(this);

        // Players already online when the plugin enables (e.g. after a plugin reload).
        for (Player player : getServer().getOnlinePlayers()) {
            implantActivation.cleanupStaleEffect(player);
            if (implantManager.isActivationPending(player.getUniqueId())) {
                implantActivation.start(player, configManager.settings().implant().joinDelayTicks());
            }
            routeTracker.restore(player);
        }
        locatorBarManager.start();
        glitchManager.start();
        virusManager.start();
        mechanicManager.start();
        lumyMoods.start();
        unreadNotifier.start();
        skins.start();
        packHost.start();
        bankManager.start();
        dossierManager.start();
        noticeManager.start();
        heatManager.start();
        guardManager.start();
        boardManager.start();
        npcManager.start();
        dreamManager.start();
        shadowManager.start();
        plusManager.start();
        myceliumManager.start();
        getServer().getServicesManager().register(OculusNpcApi.class, new NpcApi(npcManager), this, ServicePriority.Normal);
        backupManager.start();
    }

    @Override
    public void onDisable() {
        // Close menus first: once listeners are gone, items in an open menu would become takeable.
        if (guiManager != null) {
            guiManager.closeAll();
        }
        if (npcManager != null) {
            npcManager.shutdown();
        }
        if (shadowManager != null) {
            shadowManager.shutdown();
        }
        if (dreamManager != null) {
            dreamManager.shutdown();
        }
        if (myceliumManager != null) {
            myceliumManager.shutdown();
        }
        if (dossierManager != null) {
            dossierManager.shutdown();
        }
        if (guardManager != null) {
            guardManager.shutdown();
        }
        if (noticeManager != null) {
            noticeManager.shutdown();
        }
        if (boardManager != null) {
            boardManager.shutdown();
        }
        if (implantActivation != null) {
            implantActivation.cancelAll();
        }
        // Before the player storage flush: hides HUDs; progress is already recorded there.
        if (routeTracker != null) {
            routeTracker.shutdown();
        }
        if (locatorBarManager != null) {
            locatorBarManager.shutdown();
        }
        if (glitchManager != null) {
            glitchManager.shutdown();
        }
        if (packHost != null) {
            packHost.stop();
        }
        if (bankManager != null) {
            bankManager.shutdown();
        }
        if (playerStorage != null) {
            playerStorage.shutdown();
        }
        if (backupManager != null) {
            backupManager.shutdown();
        }
        if (fileWriter != null) {
            fileWriter.close();
        }
    }

    /**
     * Reloads configuration and re-reads players.yml when it is safe to do so.
     *
     * @return the outcome of the reload, for reporting to the command sender
     */
    public ReloadResult reloadOculus() {
        long start = System.nanoTime();
        int warnings = configManager.load();
        guiManager.closeAll();
        boolean playersReloaded = playerStorage.reloadIfClean();
        playerStorage.startAutosave(configManager.settings().autosaveIntervalSeconds());
        routeTracker.reloaded();
        locatorBarManager.start();
        glitchManager.start();
        packHost.start();
        boardManager.clear();
        npcManager.clear();
        myceliumManager.reloaded();
        bankManager.start(); // does nothing unless the bank is still closed
        long elapsedMs = (System.nanoTime() - start) / 1_000_000L;
        return new ReloadResult(elapsedMs, warnings, playersReloaded);
    }

    public record ReloadResult(long elapsedMs, int warnings, boolean playersReloaded) {
    }
}
