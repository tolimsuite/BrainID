package cn.tolim.brainid.support.lock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.Test;

class LockAspectTest {

  private MethodSignature signature(String type, String name) {
    MethodSignature signature = mock(MethodSignature.class);
    when(signature.getDeclaringTypeName()).thenReturn(type);
    when(signature.getName()).thenReturn(name);
    return signature;
  }

  @Test
  void defaultSuffixIsStableAcrossInstances() {
    String first = LockAspect.defaultSuffix(signature("cn.tolim.brainid.Task", "execute"), new Object[0]);
    String second = LockAspect.defaultSuffix(signature("cn.tolim.brainid.Task", "execute"), new Object[0]);

    assertThat(first).isEqualTo(second);
  }

  @Test
  void defaultSuffixDiffersForDifferentMethods() {
    String execute = LockAspect.defaultSuffix(signature("cn.tolim.brainid.Task", "execute"), new Object[0]);
    String update = LockAspect.defaultSuffix(signature("cn.tolim.brainid.Task", "update"), new Object[0]);

    assertThat(execute).isNotEqualTo(update);
  }

  @Test
  void defaultSuffixUsesArgumentValuesNotIdentity() {
    MethodSignature signature = signature("cn.tolim.brainid.Controller", "lock");
    String first = LockAspect.defaultSuffix(signature, new Object[] {new Argument("id-1")});
    String second = LockAspect.defaultSuffix(signature, new Object[] {new Argument("id-1")});

    assertThat(first).isEqualTo(second);
  }

  @Test
  void defaultSuffixDiffersForDifferentArguments() {
    MethodSignature signature = signature("cn.tolim.brainid.Controller", "lock");
    String first = LockAspect.defaultSuffix(signature, new Object[] {"id-1"});
    String second = LockAspect.defaultSuffix(signature, new Object[] {"id-2"});

    assertThat(first).isNotEqualTo(second);
  }

  private static final class Argument {
    private final String id;

    Argument(String id) {
      this.id = id;
    }

    public String getId() {
      return id;
    }
  }
}
