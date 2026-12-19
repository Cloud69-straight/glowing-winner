package app.template.patches.heesay.ui

import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.Opcode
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
        ) ?: throw PatchException("NearbyVisitHeaderView class not found")

        val method = targetClass.methods.firstOrNull {
            it.name == "b" && it.parameterTypes == listOf("I", "I", "I", "I", "I")
        } ?: throw PatchException("NearbyVisitHeaderView.b(IIIII)V not found")

        val instructions = method.implementation?.instructions?.toList()
            ?: throw PatchException("NearbyVisitHeaderView.b has no implementation")

        val invokeIndex = instructions.indexOfFirst { insn ->
            insn.opcode == Opcode.INVOKE_STATIC &&
                insn is ReferenceInstruction &&
                (insn.reference as? MethodReference)?.let { ref ->
                    ref.definingClass == "Lcom/blued/international/ui/vip/util/VipConfigManager\$a;" &&
                        ref.name == "f" &&
                        ref.returnType == "Z" &&
                        ref.parameterTypes.isEmpty()
                } == true
        }

        if (invokeIndex < 0) {
            throw PatchException("VipConfigManager\$a.f()Z call not found in NearbyVisitHeaderView.b")
        }

        val moveResultIndex = invokeIndex + 1
        val moveResultInsn = method.getInstruction(moveResultIndex)
        if (moveResultInsn.opcode != Opcode.MOVE_RESULT) {
            throw PatchException("Expected MOVE_RESULT after invoke-static, got ${moveResultInsn.opcode}")
        }

        val reg = (moveResultInsn as OneRegisterInstruction).registerA

        // Replace invoke-static + move-result with nop + const/4 v6, 0x0
        method.replaceInstruction(invokeIndex, "nop")
        method.replaceInstruction(moveResultIndex, "const/4 v$reg, 0x0")
    }
}
