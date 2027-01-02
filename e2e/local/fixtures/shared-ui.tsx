import React, { useState } from 'react';
import { createRoot } from 'react-dom/client';
import { Button, IconButton, Field, Input, Modal, Sheet, Skeleton, Tabs, Toast } from '../../../src/shared/ui';
import { usePortalUiState } from '../../../src/context/usePortalUiState';
import '../../../src/index.css';

function SharedUiFixture() {
  const [modal, setModal] = useState(false);
  const [sheet, setSheet] = useState(false);
  const [value, setValue] = useState('first');
  const [invalid, setInvalid] = useState(false);
  const [submitted, setSubmitted] = useState(false);
  const { toast, showToast } = usePortalUiState();
  return (
    <main className="space-y-4 p-3">
      <Button type="button" onClick={() => setModal(true)}>Open modal</Button>
      <Button type="button" onClick={() => setSheet(true)}>Open sheet</Button>
      <IconButton type="button" label="Icon action">+</IconButton>
      <Button type="button" className="bg-white">Caller style override</Button>
      <Tabs label="Sample tabs" value={value} onChange={setValue} items={[
        { id: 'first', label: 'First', tabId: 'tab-first', panelId: 'panel-first' },
        { id: 'disabled', label: 'Unavailable', disabled: true },
        { id: 'last', label: 'Last', tabId: 'tab-last', panelId: 'panel-last' },
      ]} />
      <section role="tabpanel" id="panel-first" aria-labelledby="tab-first" hidden={value !== 'first'}>First panel</section>
      <section role="tabpanel" id="panel-last" aria-labelledby="tab-last" hidden={value !== 'last'}>Last panel</section>
      <p id="external-note">Existing help</p>
      <Field label="Name" htmlFor="sample-name" hint="Field help" error={invalid ? 'Name is required' : undefined}>
        <Input id="sample-name" aria-describedby="external-note" />
      </Field>
      <Button type="button" onClick={() => setInvalid(current => !current)}>Toggle error</Button>
      <div data-testid="skeleton"><Skeleton className="h-8" /></div>
      <form onSubmit={event => { event.preventDefault(); setSubmitted(true); }}>
        <Button>Submit form</Button>
      </form>
      {submitted && <p>Form submitted</p>}
      <Button type="button" onClick={() => showToast('First message', 'success')}>First toast</Button>
      <Button type="button" onClick={() => showToast('Second message', 'error')}>Second toast</Button>
      {toast && <Toast message={toast.message} tone={toast.type} />}
      <Modal open={modal} onClose={() => setModal(false)} title="Sample modal">
        <button type="button" hidden>Hidden action</button>
        <button type="button" disabled>Disabled action</button>
        <div aria-hidden="true"><button type="button">Hidden from assistive technology</button></div>
        <Button type="button">Visible action</Button>
        <fieldset>
          <legend>Sample radio choice</legend>
          <label><input type="radio" name="sample-choice" value="one" /> Option one</label>
          <label><input type="radio" name="sample-choice" value="two" defaultChecked /> Option two</label>
        </fieldset>
        <Button type="button" onClick={() => setSheet(true)}>Open nested sheet</Button>
      </Modal>
      <Sheet open={sheet} onClose={() => setSheet(false)} title="Sample sheet">
        <Button type="button">Sheet action</Button>
      </Sheet>
    </main>
  );
}

createRoot(document.getElementById('root')!).render(<SharedUiFixture />);
