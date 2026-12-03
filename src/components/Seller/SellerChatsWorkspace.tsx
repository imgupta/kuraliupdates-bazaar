import React from 'react';
import { MessageSquare } from 'lucide-react';

type SellerChat = {
  id: string;
  productImage?: string;
  productTitle?: string;
  buyerName?: string;
  currentAgreedPrice?: number | string | null;
  messages: Array<{ text?: string; offer?: { status?: string; senderRole?: string } }>;
};

export const SellerChatsWorkspace: React.FC<{
  chats: SellerChat[];
  onOpenChat: (chatId: string) => void;
}> = ({ chats, onOpenChat }) => (
  <section className="space-y-3" aria-labelledby="seller-bargaining-inbox-title">
    <div className="rounded-2xl border border-amber-200 bg-amber-50 p-4">
      <h2 id="seller-bargaining-inbox-title" className="text-sm font-extrabold text-amber-900">Buyer bargaining inbox</h2>
      <p className="mt-1 text-xs text-amber-800">Open a conversation to reply, counter, accept, or decline a buyer's offer. An accepted price is applied to the buyer's cart item only; your catalogue price is not changed.</p>
    </div>
    {chats.length === 0 ? (
      <div className="rounded-2xl border border-slate-200 bg-white p-10 text-center">
        <MessageSquare className="mx-auto mb-3 h-10 w-10 text-slate-300" />
        <p className="text-sm font-bold text-slate-700">No bargaining chats yet</p>
        <p className="mt-1 text-xs text-slate-500">Buyer conversations sent to your store appear here across signed-in devices.</p>
      </div>
    ) : chats.map(chat => {
      const pending = chat.messages.filter(message => message.offer?.status === 'pending' && message.offer.senderRole === 'buyer').length;
      const latest = chat.messages[chat.messages.length - 1];
      return (
        <button key={chat.id} type="button" onClick={() => onOpenChat(chat.id)} className="w-full rounded-2xl border border-slate-200 bg-white p-4 text-left transition hover:border-blue-300 hover:shadow-sm focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600">
          <div className="flex items-start gap-3">
            <img src={chat.productImage || ''} alt="" className="h-12 w-12 rounded-xl border border-slate-100 object-cover" />
            <div className="min-w-0 flex-1">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <p className="truncate text-sm font-extrabold text-slate-900">{chat.productTitle}</p>
                {pending > 0 && <span className="rounded-full bg-amber-100 px-2 py-1 text-[10px] font-extrabold text-amber-800">{pending} offer{pending > 1 ? 's' : ''} to review</span>}
              </div>
              <p className="mt-1 text-xs text-slate-600">Buyer: {chat.buyerName}</p>
              <p className="mt-1 truncate text-xs text-slate-500">{latest?.text || 'Conversation started'}</p>
              {chat.currentAgreedPrice != null && <p className="mt-1 text-xs font-bold text-emerald-700">Agreed price: ₹{chat.currentAgreedPrice}</p>}
            </div>
          </div>
        </button>
      );
    })}
  </section>
);
