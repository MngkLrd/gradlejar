package dev.minemods.sleepdebt.integration;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;

import java.lang.reflect.InvocationTargetException;

/** Reflection boundary keeps Patchouli genuinely optional at runtime. */
public final class PatchouliCompat {
 private static final Logger LOGGER=LogUtils.getLogger();
 private static final ResourceLocation BOOK=ResourceLocation.fromNamespaceAndPath("sleepdebt","sleep_guide");
 private PatchouliCompat(){}
 public static boolean openBook(ServerPlayer player){
  try{
   Class<?> apiClass=Class.forName("vazkii.patchouli.api.PatchouliAPI");
   Object api=apiClass.getMethod("get").invoke(null);
   Class<?> contract=Class.forName("vazkii.patchouli.api.PatchouliAPI$IPatchouliAPI");
   contract.getMethod("openBookGUI",ServerPlayer.class,ResourceLocation.class).invoke(api,player,BOOK);
   return true;
  }catch(InvocationTargetException e){
   LOGGER.warn("Patchouli rejected the Sleep Debt guide open request",e.getCause());
   return false;
  }catch(ReflectiveOperationException|LinkageError e){
   LOGGER.warn("Patchouli API is unavailable or incompatible; cannot open {}",BOOK,e);
   return false;
  }
 }
}
