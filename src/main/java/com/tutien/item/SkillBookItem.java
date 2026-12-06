package com.tutien.item;

import com.tutien.skill.Skill;
import com.tutien.skill.Skills;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

/** Thien Thu Cong Phap: chuot phai = tung chieu dang chon, Shift + chuot phai = doi chieu. */
public class SkillBookItem extends Item {
    public SkillBookItem(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult use(World world, PlayerEntity user, Hand hand) {
        if (world.isClient() || !(world instanceof ServerWorld sw) || !(user instanceof ServerPlayerEntity sp)) {
            return ActionResult.SUCCESS;
        }
        ItemStack stack = user.getStackInHand(hand);
        int size = Skills.ALL.size();
        int idx = Math.floorMod(stack.getOrDefault(ModComponents.SKILL_INDEX, 0), size);

        if (user.isSneaking()) {
            idx = (idx + 1) % size;
            stack.set(ModComponents.SKILL_INDEX, idx);
            Skill s = Skills.ALL.get(idx);
            sp.sendMessage(Text.literal("Đã chọn: " + s.displayName() + " (" + s.hanName() + ")")
                    .formatted(Formatting.AQUA), true);
            return ActionResult.SUCCESS;
        }

        if (sp.getItemCooldownManager().isCoolingDown(stack)) {
            return ActionResult.FAIL;
        }
        Skill skill = Skills.ALL.get(idx);
        if (skill.cast(sw, sp)) {
            sp.getItemCooldownManager().set(stack, skill.cooldownTicks());
        }
        return ActionResult.SUCCESS;
    }
}
