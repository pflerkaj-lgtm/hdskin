package com.tvoynik.hdskin;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import org.lwjgl.input.Keyboard;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

public class GuiHDSkin extends GuiScreen {
    private GuiTextField pathField;
    private String status = "Вставь путь к PNG файлу (Ctrl+V) и нажми Enter";
    private String status2 = "";

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        pathField = new GuiTextField(0, fontRenderer, width / 2 - 150, height / 2 - 10, 300, 20);
        pathField.setMaxStringLength(500);
        pathField.setFocused(true);
        buttonList.add(new GuiButton(1, width / 2 - 100, height / 2 + 20, 200, 20, "Применить скин"));
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id == 1) applySkin();
    }

    @Override
    protected void keyTyped(char c, int key) throws IOException {
        if (key == Keyboard.KEY_RETURN) {
            applySkin();
            return;
        }
        pathField.textboxKeyTyped(c, key);
        super.keyTyped(c, key);
    }

    @Override
    protected void mouseClicked(int x, int y, int btn) throws IOException {
        super.mouseClicked(x, y, btn);
        pathField.mouseClicked(x, y, btn);
    }

    @Override
    public void updateScreen() {
        pathField.updateCursorCounter();
    }

    @Override
    public void drawScreen(int mx, int my, float pt) {
        drawDefaultBackground();
        drawCenteredString(fontRenderer, "HD Skin", width / 2, height / 2 - 60, 0xFFFFFF);
        drawCenteredString(fontRenderer, status, width / 2, height / 2 - 40, 0xAAAAAA);
        drawCenteredString(fontRenderer, status2, width / 2, height / 2 - 28, 0xFFDD55);
        pathField.drawTextBox();
        super.drawScreen(mx, my, pt);
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
    }

    private void applySkin() {
        try {
            String path = pathField.getText().trim().replace("\"", "");
            File file = new File(path);
            BufferedImage img = ImageIO.read(file);
            if (img == null) {
                status = "Это не картинка или файл не найден";
                status2 = "";
                return;
            }
            byte[] bytes = Files.readAllBytes(file.toPath());
            if (bytes.length > HDSkinMod.CHUNK * HDSkinMod.MAX_CHUNKS) {
                status = "Файл слишком большой (максимум ~4 МБ)";
                status2 = "";
                return;
            }
            ClientSkins.applyLocal(bytes);
            ClientSkins.send(bytes);
            status = "Размер: " + img.getWidth() + "x" + img.getHeight() + ", отправлено на сервер";
            status2 = ClientSkins.check();
        } catch (Exception ex) {
            status = "Ошибка: " + ex.getMessage();
            status2 = "";
            ex.printStackTrace();
        }
    }
}
