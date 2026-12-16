package cenafacil;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtList;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

/** O "cérebro" do mod: grava, reproduz, move a câmera e salva. */
public class Studio {
    public enum State { PARADO, CONTAGEM, GRAVANDO, TOCANDO }

    public record Track(String name, String skin, String model, List<Frame> frames) {}

    public record CamPoint(double x, double y, double z, float yaw, float pitch) {}

    public static final List<Track> tracks = new ArrayList<>();
    public static final List<CamPoint> points = new ArrayList<>();
    public static State state = State.PARADO;
    public static int scene = 1;
    public static int secondsPerPoint = 3;
    public static boolean useCamera = true;
    public static boolean loop = false;
    public static int tick = 0;

    private static final List<Actor> actors = new ArrayList<>();
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static List<Frame> recording;
    private static ArmorStandEntity camera;
    private static boolean oldHudHidden;
    private static ClientWorld world;
    private static int nextId = -5000;

    public static void message(String text) {
        if (mc.player != null) mc.player.sendMessage(Text.literal(text), true);
    }

    // ---------- botões ----------

    public static void toggleRecord() {
        if (state == State.GRAVANDO) {
            finishRecording();
        } else if (state == State.PARADO) {
            state = State.CONTAGEM;
            tick = 60;
        } else {
            stop();
        }
    }

    public static void togglePlay() {
        if (state != State.PARADO) {
            stop();
            return;
        }
        if (tracks.isEmpty() && points.isEmpty()) {
            message("Grave um ator primeiro (tecla R)");
            return;
        }
        state = State.TOCANDO;
        tick = 0;
        spawnActors();
        if (useCamera && !points.isEmpty()) startCamera();
    }

    public static void addPoint() {
        if (state == State.TOCANDO) return;
        ClientPlayerEntity p = mc.player;
        points.add(new CamPoint(p.getX(), p.getEyeY(), p.getZ(), p.getYaw(), p.getPitch()));
        message("Ponto de câmera " + points.size() + " marcado");
        save();
    }

    public static void removeLastActor() {
        stop();
        if (!tracks.isEmpty()) tracks.remove(tracks.size() - 1);
        save();
    }

    public static void removeLastPoint() {
        stop();
        if (!points.isEmpty()) points.remove(points.size() - 1);
        save();
    }

    public static void clear() {
        stop();
        tracks.clear();
        points.clear();
        save();
    }

    public static void nextScene() {
        stop();
        save();
        scene = scene % 5 + 1;
        load();
    }

    // ---------- a cada tick ----------

    public static void tick() {
        if (mc.world == null || mc.player == null) return;
        if (mc.world != world) {
            // trocou de mundo ou dimensão
            stop();
            world = mc.world;
        }
        if (mc.isPaused()) return;

        switch (state) {
            case CONTAGEM -> {
                if (tick % 20 == 0 && tick > 0) message("Gravando em " + tick / 20 + "...");
                if (tick-- <= 0) {
                    state = State.GRAVANDO;
                    tick = 0;
                    recording = new ArrayList<>();
                    spawnActors(); // os atores antigos atuam junto com você
                }
            }
            case GRAVANDO -> {
                recording.add(capture(mc.player));
                tick++;
                if (!mc.player.isAlive()) finishRecording();
            }
            case TOCANDO -> {
                tick++;
                if (camera != null) moveCamera(false);
                if (tick > length() + 20) {
                    if (loop) {
                        stop();
                        togglePlay();
                    } else {
                        stop();
                    }
                }
            }
            default -> {}
        }
    }

    public static int length() {
        int max = Math.max(0, points.size() - 1) * secondsPerPoint * 20;
        for (Track t : tracks) max = Math.max(max, t.frames().size());
        if (points.size() == 1) max = Math.max(max, secondsPerPoint * 20);
        return max;
    }

    private static Frame capture(ClientPlayerEntity p) {
        Frame f = new Frame();
        f.x = p.getX();
        f.y = p.getY();
        f.z = p.getZ();
        f.yaw = p.getYaw();
        f.pitch = p.getPitch();
        f.head = p.headYaw;
        f.body = p.bodyYaw;
        f.sneak = p.isSneaking();
        f.sprint = p.isSprinting();
        f.swim = p.isSwimming();
        f.swing = p.handSwinging && p.handSwingTicks == 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            f.items[slot.ordinal()] = p.getEquippedStack(slot).copy();
        }
        return f;
    }

    private static void finishRecording() {
        state = State.PARADO;
        removeActors();
        if (recording != null && recording.size() > 5) {
            tracks.add(new Track(mc.player.getName().getString(),
                    mc.player.getSkinTexture().toString(), mc.player.getModel(), recording));
            message("Ator " + tracks.size() + " gravado! Aperte H para assistir");
            save();
        }
        recording = null;
    }

    public static void stop() {
        if (state == State.GRAVANDO) {
            finishRecording();
            return;
        }
        state = State.PARADO;
        removeActors();
        if (camera != null) {
            camera = null;
            if (mc.player != null) mc.setCameraEntity(mc.player);
            mc.options.hudHidden = oldHudHidden;
        }
    }

    private static void spawnActors() {
        removeActors();
        for (Track t : tracks) {
            Actor a = new Actor(mc.world, t.name(), new Identifier(t.skin()), t.model(), t.frames());
            a.setId(nextId--);
            mc.world.addPlayer(a.getId(), a);
            actors.add(a);
        }
    }

    private static void removeActors() {
        if (mc.world != null) {
            for (Actor a : actors) mc.world.removeEntity(a.getId(), Entity.RemovalReason.DISCARDED);
        }
        actors.clear();
    }

    // ---------- câmera ----------

    private static void startCamera() {
        camera = new ArmorStandEntity(EntityType.ARMOR_STAND, mc.world);
        camera.setInvisible(true);
        moveCamera(true);
        oldHudHidden = mc.options.hudHidden;
        mc.options.hudHidden = true;
        mc.setCameraEntity(camera);
    }

    private static void moveCamera(boolean first) {
        int last = points.size() - 1;
        float pos = Math.min((float) tick / (secondsPerPoint * 20), last);
        int i = Math.min((int) pos, Math.max(0, last - 1));
        float t = pos - i;
        CamPoint a = points.get(Math.max(0, i - 1));
        CamPoint b = points.get(i);
        CamPoint c = points.get(Math.min(last, i + 1));
        CamPoint d = points.get(Math.min(last, i + 2));

        double x = spline(a.x(), b.x(), c.x(), d.x(), t);
        double y = spline(a.y(), b.y(), c.y(), d.y(), t) - camera.getStandingEyeHeight();
        double z = spline(a.z(), b.z(), c.z(), d.z(), t);
        float yaw = b.yaw() + MathHelper.wrapDegrees(c.yaw() - b.yaw()) * t;
        float pitch = MathHelper.lerp(t, b.pitch(), c.pitch());

        if (first) {
            camera.refreshPositionAndAngles(x, y, z, yaw, pitch);
            camera.headYaw = camera.prevHeadYaw = yaw;
            return;
        }
        camera.prevX = camera.lastRenderX = camera.getX();
        camera.prevY = camera.lastRenderY = camera.getY();
        camera.prevZ = camera.lastRenderZ = camera.getZ();
        camera.prevPitch = camera.getPitch();
        camera.prevHeadYaw = camera.headYaw;
        camera.prevYaw = camera.getYaw();
        float smoothYaw = camera.headYaw + MathHelper.wrapDegrees(yaw - camera.headYaw);
        camera.setPosition(x, y, z);
        camera.setYaw(smoothYaw);
        camera.setPitch(pitch);
        camera.headYaw = smoothYaw;
    }

    private static double spline(double a, double b, double c, double d, float t) {
        return 0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t
                + (3 * b - a - 3 * c + d) * t * t * t);
    }

    // ---------- salvar e carregar ----------

    private static File file() {
        String place = mc.getServer() != null
                ? mc.getServer().getSaveProperties().getLevelName()
                : mc.getCurrentServerEntry() != null ? mc.getCurrentServerEntry().address : "mundo";
        File dir = new File(mc.runDirectory, "cenafacil");
        dir.mkdirs();
        return new File(dir, place.replaceAll("[^a-zA-Z0-9_-]", "_") + "_cena" + scene + ".dat");
    }

    public static void save() {
        try {
            NbtCompound root = new NbtCompound();
            NbtList actorList = new NbtList();
            for (Track t : tracks) {
                NbtCompound n = new NbtCompound();
                n.putString("name", t.name());
                n.putString("skin", t.skin());
                n.putString("model", t.model());
                NbtList frames = new NbtList();
                for (Frame f : t.frames()) frames.add(f.save());
                n.put("frames", frames);
                actorList.add(n);
            }
            NbtList camList = new NbtList();
            for (CamPoint p : points) {
                NbtCompound n = new NbtCompound();
                n.putDouble("x", p.x());
                n.putDouble("y", p.y());
                n.putDouble("z", p.z());
                n.putFloat("yaw", p.yaw());
                n.putFloat("pitch", p.pitch());
                camList.add(n);
            }
            root.put("actors", actorList);
            root.put("camera", camList);
            root.putInt("seconds", secondsPerPoint);
            NbtIo.writeCompressed(root, file());
        } catch (Exception e) {
            message("Erro ao salvar a cena");
            e.printStackTrace();
        }
    }

    public static void load() {
        tracks.clear();
        points.clear();
        try {
            File file = file();
            if (!file.exists()) return;
            NbtCompound root = NbtIo.readCompressed(file);
            NbtList actorList = root.getList("actors", 10);
            for (int i = 0; i < actorList.size(); i++) {
                NbtCompound n = actorList.getCompound(i);
                NbtList frameList = n.getList("frames", 10);
                List<Frame> frames = new ArrayList<>();
                for (int j = 0; j < frameList.size(); j++) frames.add(Frame.load(frameList.getCompound(j)));
                tracks.add(new Track(n.getString("name"), n.getString("skin"), n.getString("model"), frames));
            }
            NbtList camList = root.getList("camera", 10);
            for (int i = 0; i < camList.size(); i++) {
                NbtCompound n = camList.getCompound(i);
                points.add(new CamPoint(n.getDouble("x"), n.getDouble("y"), n.getDouble("z"),
                        n.getFloat("yaw"), n.getFloat("pitch")));
            }
            if (root.contains("seconds")) secondsPerPoint = root.getInt("seconds");
        } catch (Exception e) {
            message("Erro ao carregar a cena");
            e.printStackTrace();
        }
    }
}
