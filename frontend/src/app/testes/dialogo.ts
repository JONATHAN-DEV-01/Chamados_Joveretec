/** O jsdom não implementa o modal do <dialog>; os navegadores, sim. Chame no beforeAll. */
export function simularDialogoModal(): void {
  const prototipo = HTMLDialogElement.prototype;
  prototipo.showModal ??= function (this: HTMLDialogElement) {
    this.open = true;
  };
  prototipo.close ??= function (this: HTMLDialogElement) {
    this.open = false;
  };
}
