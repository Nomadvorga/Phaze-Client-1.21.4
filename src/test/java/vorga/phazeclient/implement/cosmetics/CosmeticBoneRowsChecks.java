package vorga.phazeclient.implement.cosmetics;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Calls the real palette serializer without constructing a mesh or allocating any GL resources. */
public final class CosmeticBoneRowsChecks {
    private static int checks;

    public static void main(String[] args) throws Exception {
        Field access = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        access.setAccessible(true);
        sun.misc.Unsafe allocator = (sun.misc.Unsafe) access.get(null);
        for (boolean trail : new boolean[]{false, true}) {
            CosmeticsGpuRenderer.Mesh mesh = (CosmeticsGpuRenderer.Mesh)
                    allocator.allocateInstance(CosmeticsGpuRenderer.Mesh.class);
            Field trailFlag = CosmeticsGpuRenderer.Mesh.class.getDeclaredField("trail");
            trailFlag.setAccessible(true);
            trailFlag.setBoolean(mesh, trail);
            mesh.light = 0x00A00070;
            for (float sx : new float[]{1, -1, 2, -.5f}) {
                for (float angle : new float[]{0, 35, 145, 220}) {
                    MatrixStack pose = new MatrixStack();
                    pose.translate(12, -5, 7);
                    pose.scale(sx, .75f, 1.5f);
                    pose.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(angle));
                    Matrix4f p = pose.peek().getPositionMatrix();
                    Matrix3f n = pose.peek().getNormalMatrix();
                    mesh.target = ByteBuffer.allocate(96).order(ByteOrder.nativeOrder());
                    mesh.bone(p, n, .125f, .75f, .4f);
                    check(mesh.target.position() == 96, "bone remains six vec4 rows");
                    float[] expected = {
                            p.m00(), p.m10(), p.m20(), p.m30(),
                            p.m01(), p.m11(), p.m21(), p.m31(),
                            p.m02(), p.m12(), p.m22(), p.m32(),
                            n.m00, n.m10, n.m20, trail ? -.75f : .75f,
                            n.m01, n.m11, n.m21, trail ? .4f : mesh.light,
                            n.m02, n.m12, n.m22, .125f
                    };
                    for (int i = 0; i < expected.length; i++) {
                        check(Float.floatToRawIntBits(mesh.target.getFloat(i * 4)) == Float.floatToRawIntBits(expected[i]),
                                "native21 exact row " + i + ", scale=" + sx + ", angle=" + angle + ", trail=" + trail);
                    }
                    // An independently changed active normal component must alter the exact payload oracle.
                    ByteBuffer original = mesh.target;
                    mesh.target = ByteBuffer.allocate(96).order(ByteOrder.nativeOrder());
                    Matrix3f changed = new Matrix3f(n);
                    changed.m12 += .25f;
                    mesh.bone(p, changed, .125f, .75f, .4f);
                    check(original.getInt(84) != mesh.target.getInt(84), "active normal mutation changes serialized row");
                }
            }
        }
        CosmeticsGpuRenderer.Mesh lightMesh = (CosmeticsGpuRenderer.Mesh)
                allocator.allocateInstance(CosmeticsGpuRenderer.Mesh.class);
        Matrix4f identityPosition = new Matrix4f();
        Matrix3f identityNormal = new Matrix3f();
        for (int block = 0; block < 16; block++) for (int sky = 0; sky < 16; sky++) {
            lightMesh.light = (block << 4) | (sky << 20);
            lightMesh.target = ByteBuffer.allocate(96).order(ByteOrder.nativeOrder());
            lightMesh.bone(identityPosition, identityNormal, 0, 1, 1);
            int decoded = (int) lightMesh.target.getFloat(76);
            check(decoded == lightMesh.light, "packed light exact numeric roundtrip");
            check(((decoded >> 4) & 15) == block, "GLSL150 block light decode");
            check(((decoded >> 20) & 15) == sky, "GLSL150 sky light decode");
        }
        System.out.println("Cosmetic native21 bone rows CPU checks passed: " + checks);
    }

    private static void check(boolean accepted, String message) {
        checks++;
        if (!accepted) throw new AssertionError(message);
    }
}
