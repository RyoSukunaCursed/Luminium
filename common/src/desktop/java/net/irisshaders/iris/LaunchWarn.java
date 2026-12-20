package net.irisshaders.iris;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.net.URI;

public class LaunchWarn {
	public static void main(String[] args) {
		// TODO: make this translatable
		String message = BuildConfig.IS_SHARED_BETA ? "If you're seeing this, you didn't read instructions.\n (Hint: This isn't a installer. It's a mod.)" : "This file is the mod version of Luminium, meant to be installed as a Forge 26.4.1 mod alongside Vividium.";
		String fallback = BuildConfig.IS_SHARED_BETA ? "If you're seeing this, you didn't read instructions.\n (Hint: This isn't a installer. It's a mod.)" : "This file is the mod version of Luminium, meant to be installed as a Forge 26.4.1 mod alongside Vividium.";
		if (GraphicsEnvironment.isHeadless()) {
			System.err.println(fallback);
		} else {
			try {
				UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
			} catch (ReflectiveOperationException | UnsupportedLookAndFeelException ignored) {
				// Ignored
			}

			if (Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
				int option = JOptionPane.showOptionDialog(null, message, "Iris Installer", JOptionPane.YES_NO_OPTION,
					JOptionPane.INFORMATION_MESSAGE, null, null, null);

				if (option == JOptionPane.YES_OPTION) {
					try {
						Desktop.getDesktop().browse(URI.create("https://irisshaders.dev"));
					} catch (IOException e) {
						System.out.println("Welp; we're screwed.");
						e.printStackTrace();
					}
				}
			} else {
				// Fallback for Linux, etc users with no "default" browser
				JOptionPane.showMessageDialog(null, fallback);
			}
		}

		System.exit(0);
	}
}
