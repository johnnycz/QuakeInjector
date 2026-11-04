package de.haukerehfeld.quakeinjector.gui;

import de.haukerehfeld.quakeinjector.guimodel.DialogViewModel;

import javax.swing.*;
import de.haukerehfeld.quakeinjector.utils.ChangeEvent;
import de.haukerehfeld.quakeinjector.utils.ChangeListener;
import java.awt.*;

public class DialogView implements ChangeListener {

	private final DialogViewModel vm;
	private final Frame parentComponent;

	public DialogView(DialogViewModel vm, Frame parentComponent) {
		this.vm = vm;
		this.parentComponent = parentComponent;
		vm.addChangeListener(this);
	}

	@Override
	public void stateChanged(ChangeEvent e) {
		Edt.check("DialogView");
		if (vm.errorMessage != null) {
			// messages can contain package ids and file names, so never as HTML
			JOptionPane.showMessageDialog(parentComponent, PlainText.message(vm.errorMessage), vm.title,
				JOptionPane.ERROR_MESSAGE);
			vm.errorMessage = null;
			vm.title = null;
		} else if (vm.warningMessage != null) {
			JOptionPane.showMessageDialog(parentComponent, PlainText.message(vm.warningMessage), vm.title,
				JOptionPane.WARNING_MESSAGE);
			vm.warningMessage = null;
			vm.title = null;
		} else if (vm.engineOutput != null) {
			EngineOutputDialog eod = new EngineOutputDialog(parentComponent, vm.engineOutput);
			eod.pack();
			eod.setLocationRelativeTo(parentComponent);
			eod.setVisible(true);
			vm.engineOutput = null;
		} else if (vm.options != null) {
			vm.selectedOption = JOptionPane.showOptionDialog(parentComponent,
					PlainText.message(vm.optionsMessage),
					vm.title,
					JOptionPane.DEFAULT_OPTION,
					JOptionPane.QUESTION_MESSAGE,
					null,
					vm.options,
					vm.defaultOption);
			vm.optionsMessage = null;
			vm.title = null;
			vm.options = null;
			vm.defaultOption = null;
		} else if (vm.filesToOverwrite != null) {
			// Modal, so this blocks until the user answers; the install waits on the UI thread for it
			PackageOverwriteDialog pod = new PackageOverwriteDialog(parentComponent, vm.filesToOverwrite, vm.filesToWrite);
			pod.packAndShow();
			// Cancel or closing the window: no files, which cancels the install
			vm.overwritenFiles = pod.isCanceled() ? null : pod.getOverwritten();
			vm.filesToOverwrite = null;
			vm.filesToWrite = null;
		} else if (vm.engineConfigWindowShown) {
			final EngineConfigDialog d = new EngineConfigDialog(parentComponent, vm.configViewModel);

			d.pack();
			d.setLocationRelativeTo(parentComponent);
			d.setVisible(true);
		}
	}
}
