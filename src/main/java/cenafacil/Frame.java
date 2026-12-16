package cenafacil;

import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;

/** Tudo o que um ator faz em 1 tick (1/20 de segundo). */
public class Frame {
    public double x, y, z;
    public float yaw, pitch, head, body;
    public boolean sneak, sprint, swim, swing;
    public final ItemStack[] items = new ItemStack[EquipmentSlot.values().length];

    NbtCompound save() {
        NbtCompound n = new NbtCompound();
        n.putDouble("x", x);
        n.putDouble("y", y);
        n.putDouble("z", z);
        n.putFloat("yaw", yaw);
        n.putFloat("pitch", pitch);
        n.putFloat("head", head);
        n.putFloat("body", body);
        n.putBoolean("sneak", sneak);
        n.putBoolean("sprint", sprint);
        n.putBoolean("swim", swim);
        n.putBoolean("swing", swing);
        NbtList list = new NbtList();
        for (ItemStack s : items) list.add(s.writeNbt(new NbtCompound()));
        n.put("items", list);
        return n;
    }

    static Frame load(NbtCompound n) {
        Frame f = new Frame();
        f.x = n.getDouble("x");
        f.y = n.getDouble("y");
        f.z = n.getDouble("z");
        f.yaw = n.getFloat("yaw");
        f.pitch = n.getFloat("pitch");
        f.head = n.getFloat("head");
        f.body = n.getFloat("body");
        f.sneak = n.getBoolean("sneak");
        f.sprint = n.getBoolean("sprint");
        f.swim = n.getBoolean("swim");
        f.swing = n.getBoolean("swing");
        NbtList list = n.getList("items", 10);
        for (int i = 0; i < f.items.length; i++) f.items[i] = ItemStack.fromNbt(list.getCompound(i));
        return f;
    }
}
