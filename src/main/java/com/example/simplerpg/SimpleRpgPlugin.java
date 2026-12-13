package com.example.simplerpg;

import com.example.simplerpg.command.RpgCommand;
import com.example.simplerpg.mob.BossManager;
import com.example.simplerpg.mob.MobListener;
import com.example.simplerpg.rpg.PlayerListener;
import com.example.simplerpg.rpg.PlayerService;
import com.example.simplerpg.rpg.SkillCaster;
import com.example.simplerpg.ui.ClassMenu;
import com.example.simplerpg.world.RpgWorld;
import com.example.simplerpg.world.WorldListener;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

/**
 * SimpleRPG
 *  - 직업 3종(전사·마법사·궁수), 직업별 스킬 4개 (핫바 2~5번 칸 아이템 우클릭)
 *  - 몬스터 5종: 자연 스폰 적대 몹 일부가 RPG 몬스터로 교체됨
 *  - 보스 3종: 투기장 제단(신호기) 우클릭으로 소환, 관리자는 /rpg boss 로 어디서든
 *  - RPG 월드: 처음 켜질 때 시작의 마을(직업 석상)과 투기장 3곳을 자동 건설, 거리별 몬스터 지역
 *  - 레벨·경험치·마나, players.yml 저장
 */
public final class SimpleRpgPlugin extends JavaPlugin {

    private PlayerService players;
    private BossManager bosses;
    private RpgWorld rpgWorld;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getConfig().options().copyDefaults(true);   // 업데이트로 추가된 설정 항목을 기존 config.yml 에 채움
        saveConfig();
        Keys.init(this);

        players = new PlayerService(this);
        bosses = new BossManager(this);
        rpgWorld = new RpgWorld(this, bosses);
        ClassMenu classMenu = new ClassMenu(players);
        SkillCaster caster = new SkillCaster(this, players);

        var pm = getServer().getPluginManager();
        pm.registerEvents(classMenu, this);
        pm.registerEvents(new PlayerListener(this, players, caster, classMenu), this);
        pm.registerEvents(new MobListener(this, players, bosses, rpgWorld), this);
        pm.registerEvents(new WorldListener(rpgWorld, players), this);

        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                event.registrar().register("rpg", "SimpleRPG 명령어 (직업·정보·스킬·도감)", List.of("알피지"),
                        new RpgCommand(players, classMenu, bosses, rpgWorld)));

        // /reload 등으로 이미 접속해 있는 플레이어
        for (Player p : getServer().getOnlinePlayers()) {
            players.load(p);
            players.giveSkillItems(p);
        }
        players.startTicker();
        rpgWorld.init();   // 처음이면 시작의 마을·보스 투기장 건설
    }

    @Override
    public void onDisable() {
        if (rpgWorld != null) rpgWorld.shutdown();
        if (bosses != null) bosses.removeAll();
        if (players != null) {
            players.stopTicker();
            players.saveAll();
        }
    }
}
