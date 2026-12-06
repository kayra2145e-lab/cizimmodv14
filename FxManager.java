package com.cizim;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Çizimlerin oyundaki etkilerini (model + efekt) yönetir. Her şey komutlarla yapılır. */
public final class FxManager {
    private FxManager() {}

    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final List<Fx> ACTIVE = new ArrayList<>();
    private static int counter = 0;
    public static final int MAX_ACTIVE = 6;
    public static String lastNote = "";

    private static final class Fx {
        int id;
        Kind kind;
        String tag;
        String sel;       // @a[name=...,limit=1]
        String owner;
        UUID targetId;
        int age = 0;
        int maxAge;
        double wx, wy, wz; // portal yürüyüşçüsünün konumu
        int caughtAt = -1;
        boolean scaled = false;
        boolean perm = false;
        int drawingId = -1;
        int groundTicks = 0;
        String dim = "minecraft:overworld";
        String rainType = "tnt";
    }

    public static void exec(MinecraftServer s, String cmd) {
        try {
            s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), cmd);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void cleanAll(MinecraftServer s) {
        exec(s, "kill @e[tag=ciz_fx]");
        ACTIVE.clear();
    }

    public static int pendingDrawingId = -1;

    public static boolean closeParachute(MinecraftServer s, java.util.UUID owner) {
        Iterator<Fx> it = ACTIVE.iterator();
        while (it.hasNext()) {
            Fx fx = it.next();
            if (fx.kind == Kind.PARACHUTE && fx.targetId.equals(owner)) {
                end(s, fx);
                it.remove();
                return true;
            }
        }
        return false;
    }

    public static boolean isFull() {
        return ACTIVE.size() >= MAX_ACTIVE;
    }

    private static String fmt(double v) {
        return String.format(Locale.ROOT, "%.3f", v);
    }

    private static String rootSel(Fx fx) {
        return "@e[tag=" + fx.tag + ",type=minecraft:armor_stand,limit=1]";
    }

    public static String dimOf(net.minecraft.world.entity.Entity e) {
        String r = String.valueOf(e.level().dimension());
        int i = r.lastIndexOf("/ "), j = r.lastIndexOf(']');
        if (i >= 0 && j > i) return r.substring(i + 2, j).trim();
        return "minecraft:overworld";
    }

    private static void netherThrow(MinecraftServer s, Fx fx, ServerPlayer t) {
        String name = t.getName().getString();
        if (!dimOf(t).endsWith("the_nether")) {
            long x = Math.round(t.getX() / 8.0), z = Math.round(t.getZ() / 8.0);
            exec(s, "execute in minecraft:the_nether run spreadplayers " + x + " " + z + " 0 24 under 110 false @a[name=" + name + "]");
        } else {
            long x = Math.round(t.getX() * 8.0), z = Math.round(t.getZ() * 8.0);
            exec(s, "execute in minecraft:overworld run spreadplayers " + x + " " + z + " 0 24 false @a[name=" + name + "]");
        }
        exec(s, "title " + name + " actionbar {\"text\":\"Portal seni başka bir boyuta attı!\",\"color\":\"dark_purple\"}");
    }

    private static String rainTypeOf(String hint) {
        java.util.Set<String> t = new java.util.HashSet<>(java.util.Arrays.asList(ItemResolver.normalize(hint).split(" ")));
        for (String k : new String[]{"ors", "ok", "inek", "creeper", "elmas", "altin", "zumrut", "kum", "yildirim"}) {
            if (t.contains(k)) return k;
        }
        if (t.contains("anvil")) return "ors";
        return "tnt";
    }

    private static String rainSummon(String type, String dx, String dz) {
        String p = " ~" + dx + " ~16 ~" + dz;
        return switch (type) {
            case "ors" -> "summon minecraft:falling_block" + p
                    + " {BlockState:{Name:\"minecraft:anvil\"},HurtEntities:1b,FallHurtAmount:2.0f,FallHurtMax:40,Time:1}";
            case "ok" -> "summon minecraft:arrow" + p + " {Motion:[0.0,-1.6,0.0]}";
            case "inek" -> "summon minecraft:cow" + p;
            case "creeper" -> "summon minecraft:creeper" + p + " {Fuse:20,ignited:1b}";
            case "elmas" -> "summon minecraft:item" + p + " {Item:{id:\"minecraft:diamond\",count:1}}";
            case "altin" -> "summon minecraft:item" + p + " {Item:{id:\"minecraft:gold_ingot\",count:1}}";
            case "zumrut" -> "summon minecraft:item" + p + " {Item:{id:\"minecraft:emerald\",count:1}}";
            case "kum" -> "summon minecraft:falling_block" + p + " {BlockState:{Name:\"minecraft:sand\"},Time:1}";
            case "yildirim" -> "summon minecraft:lightning_bolt ~" + dx + " ~ ~" + dz;
            default -> "summon minecraft:tnt" + p + " {fuse:50}";
        };
    }

    /** Orbital strike: verilen noktaya gökten ışın + büyük patlama. */
    public static void orbital(MinecraftServer s, ServerPlayer owner, double x, double y, double z) {
        Fx fx = new Fx();
        fx.id = ++counter;
        fx.kind = Kind.ORBITAL;
        fx.tag = "czfx" + fx.id;
        fx.owner = owner.getName().getString();
        fx.sel = "@a[name=" + fx.owner + ",limit=1]";
        fx.targetId = owner.getUUID();
        fx.wx = x;
        fx.wy = y;
        fx.wz = z;
        fx.dim = dimOf(owner);
        fx.maxAge = 70;
        ACTIVE.add(fx);
    }

    private static void spawn(MinecraftServer s, Fx fx, String positioned, String passengers) {
        if (fx.kind.headModel()) return;
        String summon = "summon minecraft:armor_stand ~ ~ ~ {Invisible:1b,Marker:1b,NoGravity:1b,Invulnerable:1b,Silent:1b,"
                + "Tags:[\"ciz_fx\",\"" + fx.tag + "\"],Passengers:[" + passengers + "]}";
        exec(s, "execute at " + fx.sel + " " + positioned + " run " + summon);
    }

    private static void follow(MinecraftServer s, Fx fx, double dy) {
        if (fx.kind.headModel()) return;
        exec(s, "execute at " + fx.sel + " run tp " + rootSel(fx) + " ~ ~" + fmt(dy) + " ~");
    }

    /** Efekti başlatır. false: başlatılamadı. */
    public static boolean start(MinecraftServer s, ServerPlayer owner, ServerPlayer target, Drawing d) {
        String tname = target.getName().getString();
        String oname = owner.getName().getString();
        if (!NAME.matcher(tname).matches() || !NAME.matcher(oname).matches()) {
            EventLogger.log("FX-", EventLogger.coord(target), d.kind().label + " (isim geçersiz)", false);
            return false;
        }
        if (isFull()) {
            EventLogger.log("FX-", EventLogger.coord(target), d.kind().label + " (çok efekt)", false);
            return false;
        }

        lastNote = "";
        Fx fx = new Fx();
        fx.id = ++counter;
        fx.kind = d.kind();
        fx.tag = "czfx" + fx.id;
        fx.sel = "@a[name=" + tname + ",limit=1]";
        fx.owner = oname;
        fx.targetId = target.getUUID();
        fx.perm = Kind.permanent(d.hint());

        switch (fx.kind) {
            case PARACHUTE -> {
                fx.maxAge = Integer.MAX_VALUE;
                fx.drawingId = pendingDrawingId;
                spawn(s, fx, "positioned ~ ~4.2 ~", Model.dome(d.px(), fx.tag));
                exec(s, "effect give " + fx.sel + " minecraft:slow_falling 3 0 true");
            }
            case FLY_HOUSE -> {
                fx.maxAge = 600;
                spawn(s, fx, "positioned ~ ~-0.3 ~", Model.passengers(d.px(), false, 3.4, true, fx.tag));
                exec(s, "effect give " + fx.sel + " minecraft:levitation 8 1 true");
            }
            case AVATAR -> {
                // Gerçek skin değişimi (istemcide), model/efekt yok
                boolean ok = SkinManager.apply(s, target, d, fx.perm);
                EventLogger.log("FX-SKIN", EventLogger.coord(target), "Avatar" + (fx.perm ? " (kalıcı)" : ""), ok);
                lastNote = fx.perm ? "ölene kadar" : "90 sn";
                return ok;
            }
            case PORTAL -> {
                fx.maxAge = 600;
                double yaw = Math.toRadians(target.getYRot());
                double dx = Math.sin(yaw) * 14.0;
                double dz = -Math.cos(yaw) * 14.0;
                fx.wx = target.getX() + dx;
                fx.wy = target.getY();
                fx.wz = target.getZ() + dz;
                Model.Opts wo = new Model.Opts(false, 3.2, true, fx.tag);
                wo.blocks = Model.portalBlocks();
                spawn(s, fx, "positioned ~" + fmt(dx) + " ~ ~" + fmt(dz), Model.passengers(d.px(), wo));
                target.sendSystemMessage(Component.literal("§5Arkanda bir portal var..."), true);
            }
            case FIRE -> {
                fx.maxAge = 200;
                spawn(s, fx, "positioned ~ ~0.06 ~", Model.passengers(d.px(), true, 7.0, false, fx.tag));
            }
            case SWING -> {
                fx.maxAge = 400;
                spawn(s, fx, "positioned ~ ~3 ~", Model.passengers(d.px(), false, 1.0, true, fx.tag));
                exec(s, "effect give " + fx.sel + " minecraft:jump_boost 20 6 true");
                exec(s, "effect give " + fx.sel + " minecraft:speed 20 1 true");
            }
            case HAND -> {
                fx.maxAge = 700;
                double hyaw = Math.toRadians(target.getYRot());
                double hdx = Math.sin(hyaw) * 16.0;
                double hdz = -Math.cos(hyaw) * 16.0;
                fx.wx = target.getX() + hdx;
                fx.wy = target.getY() + 6.0;
                fx.wz = target.getZ() + hdz;
                spawn(s, fx, "positioned ~" + fmt(hdx) + " ~6 ~" + fmt(hdz),
                        Model.passengers(d.px(), new Model.Opts(false, 6.5, true, fx.tag)));
                exec(s, "title " + tname + " actionbar {\"text\":\"Dev bir el sana doğru geliyor!\",\"color\":\"red\"}");
            }
            case TNT_RAIN -> {
                fx.maxAge = 200;
                spawn(s, fx, "positioned ~ ~2.8 ~", Model.passengers(d.px(), new Model.Opts(false, 1.0, true, fx.tag)));
                fx.rainType = rainTypeOf(d.hint());
                lastNote = fx.rainType + " yağıyor";
                exec(s, "title " + tname + " actionbar {\"text\":\"Gökten yağmur başlıyor!\",\"color\":\"red\"}");
            }
            case LIGHTNING -> {
                fx.maxAge = 110;
                spawn(s, fx, "positioned ~ ~2.8 ~", Model.passengers(d.px(), new Model.Opts(false, 1.0, true, fx.tag)));
                lastNote = "5 yıldırım";
            }
            case METEOR -> {
                fx.maxAge = 170;
                spawn(s, fx, "positioned ~ ~2.8 ~", Model.passengers(d.px(), new Model.Opts(false, 1.0, true, fx.tag)));
                lastNote = "meteor yağmuru";
                exec(s, "title " + tname + " actionbar {\"text\":\"Gökten meteor geliyor!\",\"color\":\"gold\"}");
            }
            case CAGE -> {
                fx.maxAge = 200;
                spawn(s, fx, "positioned ~ ~3.4 ~", Model.passengers(d.px(), new Model.Opts(false, 1.0, true, fx.tag)));
                String at = "execute at " + fx.sel + " run fill ";
                exec(s, at + "~-1 ~ ~-1 ~1 ~3 ~-1 minecraft:iron_bars replace minecraft:air");
                exec(s, at + "~-1 ~ ~1 ~1 ~3 ~1 minecraft:iron_bars replace minecraft:air");
                exec(s, at + "~-1 ~ ~-1 ~-1 ~3 ~1 minecraft:iron_bars replace minecraft:air");
                exec(s, at + "~1 ~ ~-1 ~1 ~3 ~1 minecraft:iron_bars replace minecraft:air");
                exec(s, at + "~-1 ~3 ~-1 ~1 ~3 ~1 minecraft:iron_bars replace minecraft:air");
                lastNote = "10 sn kafes";
            }
            case FREEZE -> {
                fx.maxAge = 130;
                spawn(s, fx, "positioned ~ ~2.8 ~", Model.passengers(d.px(), new Model.Opts(false, 1.0, true, fx.tag)));
                exec(s, "effect give " + fx.sel + " minecraft:slowness 6 7 true");
                exec(s, "effect give " + fx.sel + " minecraft:mining_fatigue 6 2 true");
                exec(s, "effect give " + fx.sel + " minecraft:weakness 6 1 true");
                lastNote = "6 sn donmuş";
            }
            case BUFF -> {
                int n = BuffParser.apply(s, fx.sel, d.hint());
                lastNote = n + " efekt";
                return n > 0;
            }
            case CHAOS -> {
                fx.maxAge = fx.perm ? Integer.MAX_VALUE / 2 : 600;
                spawn(s, fx, "positioned ~ ~2.6 ~", Model.passengers(d.px(), false, 1.2, true, fx.tag));
                chaos(s, fx, d.hint());
            }
            case MARK -> {
                fx.maxAge = 400;
                spawn(s, fx, "positioned ~ ~2.6 ~", Model.passengers(d.px(), false, 1.2, true, fx.tag));
                exec(s, "effect give " + fx.sel + " minecraft:glowing 25 0 true");
            }
        }
        ACTIVE.add(fx);
        EventLogger.log("FX" + fx.id, EventLogger.coord(target), fx.kind.label, true);
        return true;
    }

    private static int chaosIndex(String hint) {
        String n = ItemResolver.normalize(hint);
        java.util.Set<String> t = new java.util.HashSet<>(java.util.Arrays.asList(n.split(" ")));
        if (n.contains("obez") || n.contains("sisman") || n.contains("sisko")) return 9;
        if (n.contains("dev") || n.contains("buyuk") || n.contains("kocaman")) return 0;
        if (n.contains("kucuk") || n.contains("cuce") || n.contains("minik")) return 1;
        if (n.contains("hiz") || n.contains("yildirim") || n.contains("kos")) return 2;
        if (n.contains("zehir") || n.contains("kus") || n.contains("sis")) return 3;
        if (n.contains("guc") || n.contains("kas") || n.contains("yumruk")) return 4;
        if (n.contains("buz") || n.contains("kar") || n.contains("donmus") || t.contains("don")) return 5;
        if (n.contains("ucmak") || t.contains("uc") || n.contains("bulut") || n.contains("hava")) return 6;
        if (n.contains("gorunmez") || n.contains("hayalet") || n.contains("gizli")) return 7;
        return Math.floorMod(n.hashCode(), 9);
    }

    private static String dur(Fx fx, int sec) {
        return fx.perm ? "infinite" : String.valueOf(sec);
    }

    private static void chaos(MinecraftServer s, Fx fx, String hint) {
        int i = chaosIndex(hint);
        String x = fx.sel;
        switch (i) {
            case 0 -> {
                lastNote = "Dev oldu";
                exec(s, "attribute " + x + " minecraft:scale base set 3");
                exec(s, "effect give " + x + " minecraft:slowness " + dur(fx, 30) + " 0 true");
                fx.scaled = true;
            }
            case 1 -> {
                lastNote = "Cüce oldu";
                exec(s, "attribute " + x + " minecraft:scale base set 0.4");
                exec(s, "effect give " + x + " minecraft:speed " + dur(fx, 30) + " 1 true");
                fx.scaled = true;
            }
            case 2 -> {
                lastNote = "Çılgın hız";
                exec(s, "effect give " + x + " minecraft:speed " + dur(fx, 25) + " 4 true");
                exec(s, "effect give " + x + " minecraft:jump_boost " + dur(fx, 25) + " 2 true");
            }
            case 3 -> {
                lastNote = "Zehirli sis";
                exec(s, "effect give " + x + " minecraft:nausea 15 0 true");
                exec(s, "effect give " + x + " minecraft:blindness 6 0 true");
            }
            case 4 -> {
                lastNote = "Süper güç ama aç";
                exec(s, "effect give " + x + " minecraft:strength " + dur(fx, 30) + " 2 true");
                exec(s, "effect give " + x + " minecraft:hunger " + dur(fx, 30) + " 3 true");
            }
            case 5 -> {
                lastNote = "Buz kesti";
                exec(s, "effect give " + x + " minecraft:slowness 20 3 true");
                exec(s, "execute at " + x + " run particle minecraft:snowflake ~ ~1 ~ 0.5 0.8 0.5 0.02 60");
            }
            case 6 -> {
                lastNote = "Bulut gibi uçuyor";
                exec(s, "effect give " + x + " minecraft:levitation 6 1 true");
            }
            case 7 -> {
                lastNote = "Hayalet";
                exec(s, "effect give " + x + " minecraft:invisibility " + dur(fx, 30) + " 0 true");
                exec(s, "effect give " + x + " minecraft:speed " + dur(fx, 30) + " 1 true");
                exec(s, "effect give " + x + " minecraft:weakness " + dur(fx, 30) + " 1 true");
            }
            default -> {
                lastNote = "Ateş ayağı";
                exec(s, "effect give " + x + " minecraft:fire_resistance " + dur(fx, 30) + " 0 true");
                exec(s, "effect give " + x + " minecraft:jump_boost " + dur(fx, 30) + " 3 true");
                exec(s, "effect give " + x + " minecraft:glowing " + dur(fx, 30) + " 0 true");
            }
        }
        if (fx.perm) lastNote += " (ölene kadar)";
    }

    private static void end(MinecraftServer s, Fx fx) {
        if (fx.scaled) exec(s, "attribute " + fx.sel + " minecraft:scale base set 1");
        if (fx.kind == Kind.CAGE) {
            exec(s, "execute at " + rootSel(fx) + " run fill ~-1 ~ ~-1 ~1 ~3 ~1 minecraft:air replace minecraft:iron_bars");
        }
        exec(s, "kill @e[tag=" + fx.tag + "]");
        if (fx.kind == Kind.PARACHUTE) exec(s, "effect clear " + fx.sel + " minecraft:slow_falling");
    }

    public static void tick(MinecraftServer s) {
        if (ACTIVE.isEmpty()) return;
        Iterator<Fx> it = ACTIVE.iterator();
        while (it.hasNext()) {
            Fx fx = it.next();
            fx.age++;
            ServerPlayer t = s.getPlayerList().getPlayer(fx.targetId);
            boolean needTarget = fx.kind != Kind.FIRE && fx.kind != Kind.ORBITAL;

            if (fx.age >= fx.maxAge || (needTarget && (t == null || !t.isAlive()))) {
                end(s, fx);
                it.remove();
                continue;
            }

            switch (fx.kind) {
                case PARACHUTE -> {
                    follow(s, fx, 4.2);
                    if (fx.age % 20 == 0) {
                        if (!t.onGround()) {
                            fx.groundTicks = 0;
                            exec(s, "effect give " + fx.sel + " minecraft:slow_falling 3 0 true");
                            if (!CizMod.damageDrawingItem(t, fx.drawingId)) {
                                t.sendSystemMessage(Component.literal("§cParaşüt bozuldu!"));
                                end(s, fx);
                                it.remove();
                                continue;
                            }
                        } else {
                            fx.groundTicks++;
                            if (fx.groundTicks >= 4) {
                                end(s, fx);
                                it.remove();
                                continue;
                            }
                        }
                    }
                }
                case FLY_HOUSE -> follow(s, fx, -0.3);
                case AVATAR -> follow(s, fx, 0.0);
                case SWING -> follow(s, fx, 3.0);
                case MARK -> follow(s, fx, 2.6);
                case CHAOS -> follow(s, fx, 2.6);
                case PORTAL -> {
                    if (fx.caughtAt < 0) {
                        double dx = t.getX() - fx.wx, dy = t.getY() - fx.wy, dz = t.getZ() - fx.wz;
                        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
                        if (dist < 2.2) {
                            fx.caughtAt = fx.age;
                            netherThrow(s, fx, t);
                            exec(s, "kill @e[tag=" + fx.tag + "]");
                            fx.maxAge = fx.age + 3;
                            exec(s, "execute at " + fx.sel + " run playsound minecraft:block.portal.trigger master @a ~ ~ ~ 1 1");
                        } else {
                            double stepLen = 0.24;
                            fx.wx += dx / dist * stepLen;
                            fx.wy += dy / dist * stepLen;
                            fx.wz += dz / dist * stepLen;
                        }
                    }
                    if (fx.caughtAt >= 0) {
                        fx.wx = t.getX();
                        fx.wy = t.getY();
                        fx.wz = t.getZ();
                        if (fx.age - fx.caughtAt > 60) {
                            end(s, fx);
                            it.remove();
                            continue;
                        }
                    }
                    double bob = Math.sin(fx.age * 0.5) * 0.15;
                    exec(s, "tp " + rootSel(fx) + " " + fmt(fx.wx) + " " + fmt(fx.wy + bob) + " " + fmt(fx.wz));
                }
                case TNT_RAIN -> {
                    if (fx.age % 8 == 0) {
                        var rnd = java.util.concurrent.ThreadLocalRandom.current();
                        exec(s, "execute at " + fx.sel + " run " + rainSummon(fx.rainType,
                                fmt(rnd.nextDouble(-6, 6)), fmt(rnd.nextDouble(-6, 6))));
                    }
                }
                case LIGHTNING -> {
                    follow(s, fx, 2.8);
                    if (fx.age % 20 == 10) {
                        var rnd = java.util.concurrent.ThreadLocalRandom.current();
                        exec(s, "execute at " + fx.sel + " run summon minecraft:lightning_bolt ~" + fmt(rnd.nextDouble(-1.5, 1.5))
                                + " ~ ~" + fmt(rnd.nextDouble(-1.5, 1.5)));
                    }
                }
                case METEOR -> {
                    follow(s, fx, 2.8);
                    if (fx.age % 16 == 0) {
                        var rnd = java.util.concurrent.ThreadLocalRandom.current();
                        exec(s, "execute at " + fx.sel + " run summon minecraft:fireball ~" + fmt(rnd.nextDouble(-5, 5))
                                + " ~18 ~" + fmt(rnd.nextDouble(-5, 5))
                                + " {Motion:[0.0,-1.5,0.0],power:[0.0,-0.15,0.0],ExplosionPower:1}");
                    }
                }
                case CAGE -> { }
                case FREEZE -> {
                    follow(s, fx, 2.8);
                    if (fx.age % 5 == 0) {
                        exec(s, "execute at " + fx.sel + " run particle minecraft:snowflake ~ ~1 ~ 0.4 0.8 0.4 0.02 20");
                    }
                }
                case ORBITAL -> {
                    String at = "execute in " + fx.dim + " positioned " + fmt(fx.wx) + " " + fmt(fx.wy) + " "
                            + fmt(fx.wz) + " run ";
                    if (fx.age == 1) exec(s, at + "playsound minecraft:block.beacon.activate master @a ~ ~ ~ 6 2");
                    if (fx.age < 55 && fx.age % 2 == 0) {
                        exec(s, at + "particle minecraft:end_rod ~ ~30 ~ 0.15 30 0.15 0 25 force");
                    }
                    if (fx.age < 55 && fx.age % 10 == 0) exec(s, at + "particle minecraft:flash ~ ~1 ~ 0 0 0 0 1 force");
                    if (fx.age == 55) {
                        exec(s, at + "summon minecraft:creeper ~ ~ ~ {Fuse:0,ignited:1b,ExplosionRadius:14,Silent:1b}");
                        exec(s, at + "summon minecraft:lightning_bolt ~ ~ ~");
                        exec(s, at + "playsound minecraft:entity.generic.explode master @a ~ ~ ~ 8 0.5");
                    }
                }
                case HAND -> {
                    if (fx.caughtAt < 0) {
                        double dx = t.getX() - fx.wx, dy = t.getY() + 1.0 - fx.wy, dz = t.getZ() - fx.wz;
                        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
                        if (dist < 2.5) {
                            fx.caughtAt = fx.age;
                            exec(s, "effect give " + fx.sel + " minecraft:levitation 2 5 true");
                                        exec(s, "title " + t.getName().getString()
                                    + " actionbar {\"text\":\"Dev el seni yakaladı!\",\"color\":\"dark_red\"}");
                        } else {
                            double stepLen = 0.25;
                            fx.wx += dx / dist * stepLen;
                            fx.wy += dy / dist * stepLen;
                            fx.wz += dz / dist * stepLen;
                        }
                    } else {
                        fx.wx = t.getX();
                        fx.wy = t.getY() + 1.0;
                        fx.wz = t.getZ();
                        if (fx.age - fx.caughtAt > 90) {
                            end(s, fx);
                            it.remove();
                            continue;
                        }
                    }
                    exec(s, "tp " + rootSel(fx) + " " + fmt(fx.wx) + " " + fmt(fx.wy) + " " + fmt(fx.wz));
                }
                case FIRE -> {
                    if (fx.age % 5 == 0) {
                        exec(s, "execute at " + rootSel(fx) + " run particle minecraft:flame ~ ~0.3 ~ 2.5 0.3 2.5 0.02 25");
                    }
                    if (fx.age % 20 == 0) {
                        exec(s, "execute at " + rootSel(fx) + " as @a[distance=..4.5,name=!" + fx.owner
                                + "] run damage @s 2 minecraft:in_fire");
                    }
                }
            }
        }
    }
}
