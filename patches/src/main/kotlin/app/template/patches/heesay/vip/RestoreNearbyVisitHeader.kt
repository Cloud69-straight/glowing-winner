package app.template.patches.heesay.ui

import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

@Suppress("unused")
val restoreNearbyVisitHeaderPatch = bytecodePatch(
    name = "Restore Nearby Visit Header",
    description = "Prevents NearbyVisitHeaderView from hiding the 3-card summary strip when SVIP is spoofed.",
) {
    compatibleWith(
        Compatibility(
            packageName = "com.blued.international",
            name = "HeeSay",
        )
    )

    execute {
        val targetClass = mutableClassDefByOrNull(
            "Lcom/blued/international/ui/nearby/bizview/nearby/visit/NearbyVisitHeaderView;"
        ) ?: return@execute

        val method = targetClass.methods.firstOrNull {
            it.name == "b" && it.parameterTypes == listOf("I", "I", "I", "I", "I")
        } ?: return@execute

        val instructions = method.implementation?.instructions ?: return@execute

        // Locate the invoke-static to VipConfigManager$a.f()Z inside b(IIIII)V
        val invokeIndex = instructions.indexOfFirst { insn ->
            if (insn !is ReferenceInstruction) return@indexOfFirst false
            val ref = insn.reference as? MethodReference ?: return@indexOfFirst false
            ref.definingClass == "Lcom/blued/international/ui/vip/util/VipConfigManager\$a;" &&
                ref.name == "f" &&
                ref.returnType == "Z" &&
                ref.parameterTypes.isEmpty()
        }

        if (invokeIndex >= 0) {
            val moveResultIndex = (invokeIndex + 1 until instructions.size).firstOrNull { idx ->
                instructions[idx].opcode.name.startsWith("MOVE_RESULT")
            } ?: return@execute

            val reg = (method.getInstruction(moveResultIndex) as OneRegisterInstruction).registerA
            // Only safe for v0-v15; if your build uses v16+, swap to a branch-nop fallback
            if (reg <= 15) {
                method.replaceInstruction(moveResultIndex, "const/4 v$reg, 0x0")
            }
        }
    }
}
