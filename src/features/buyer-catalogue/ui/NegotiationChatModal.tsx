import React, { useEffect, useState } from 'react';
import { X, Send, Tag, CheckCircle2, XCircle, ArrowRight, MessageSquare, AlertCircle } from 'lucide-react';
import { useApp } from '../../../context/AppContext';
import { Button, IconButton, useDialogFocus } from '../../../shared/ui';
import { formatINR } from '../../../shared/formatters/money';

export const NegotiationChatModal: React.FC = () => {
  const {
    activeChatId,
    setActiveChatId,
    chats,
    sendMessage,
    respondToOffer,
    addToCart,
    cart,
    products,
    role,
    user,
    showToast,
  } = useApp();

  const [inputMessage, setInputMessage] = useState('');
  const [customOfferPrice, setCustomOfferPrice] = useState('');
  const [counteringOfferId, setCounteringOfferId] = useState<string | null>(null);
  const hasCurrentChat = Boolean(activeChatId && chats.some(chat => chat.id === activeChatId));
  const dialogRef = useDialogFocus(() => setActiveChatId(null), hasCurrentChat);

  useEffect(() => {
    setCounteringOfferId(null);
    setCustomOfferPrice('');
    setInputMessage('');
  }, [activeChatId]);

  if (!activeChatId) return null;

  const currentChat = chats.find(c => c.id === activeChatId);
  if (!currentChat) return null;

  const targetProduct = products.find(p => p.id === currentChat.productId);
  const basePrice = targetProduct
    ? Math.round(targetProduct.sellerPrice * (1 - (targetProduct.additionalDiscountPercent || 0) / 100))
    : currentChat.originalPrice ?? 500;

  const isOpening = currentChat.id.startsWith('pending-');
  const isAccepted = String(currentChat.bargainStatus || (currentChat.currentAgreedPrice != null ? 'ACCEPTED' : '')).toUpperCase() === 'ACCEPTED';
  const acceptedOfferAlreadyInCart = cart.some(item => item.acceptedOfferId === currentChat.currentAgreedOfferId && !!currentChat.currentAgreedOfferId);
  const handleSendTextMessage = (e: React.FormEvent) => {
    e.preventDefault();
    if (isOpening) {
      showToast('Connecting to the seller. Please wait a moment before sending.', 'info');
      return;
    }
    if (!inputMessage.trim()) return;
    sendMessage(activeChatId, inputMessage.trim());
    setInputMessage('');
  };

  const handleSendOffer = (offeredPrice: number) => {
    if (isOpening) {
      showToast('Connecting to the seller. Please wait before making an offer.', 'info');
      return;
    }
    if (counteringOfferId) {
      respondToOffer(activeChatId, counteringOfferId, 'counter', offeredPrice);
      setCounteringOfferId(null);
      setCustomOfferPrice('');
      return;
    }
    const offer = {
      id: `off-${Date.now()}`,
      productId: currentChat.productId,
      productTitle: targetProduct?.title || currentChat.productTitle,
      productImage: targetProduct?.image || currentChat.productImage,
      originalPrice: currentChat.originalPrice ?? (targetProduct?.sellerPrice || basePrice),
      offeredPrice,
      senderRole: (role === 'seller' ? 'seller' : 'buyer') as 'buyer' | 'seller',
      quantity: 1,
      status: 'pending' as const,
    };
    sendMessage(
      activeChatId,
      `I would like to propose a negotiated price of ${formatINR(offeredPrice)} for ${offer.productTitle}.`,
      offer
    );
    setCustomOfferPrice('');
  };

  return (
    <div ref={dialogRef} role="dialog" aria-modal="true" aria-label="Price bargaining and chat" className="fixed inset-0 z-50 flex items-center justify-center p-3 sm:p-4 bg-slate-900/60 backdrop-blur-sm animate-in fade-in">
      <div className="bg-white rounded-3xl shadow-2xl max-w-2xl w-full h-[85vh] max-h-[700px] flex flex-col border border-slate-200 overflow-hidden">
        {/* Header */}
        <div className="px-5 py-3.5 bg-gradient-to-r from-amber-500 via-orange-500 to-amber-600 text-white flex items-center justify-between">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-xl bg-white/20 flex items-center justify-center text-white backdrop-blur-xs">
              <MessageSquare className="w-5 h-5" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h3 className="font-extrabold text-sm sm:text-base leading-tight">
                  Price Bargaining &amp; Chat
                </h3>
                <span className="bg-white/20 text-white text-[10px] font-bold px-2 py-0.5 rounded-full">
                  {isOpening ? 'CONNECTING…' : 'LIVE DEALS'}
                </span>
              </div>
              <p className="text-xs text-amber-100 flex items-center gap-1">
                With: <strong className="text-white">{currentChat.sellerName}</strong> &bull; Buyer: {currentChat.buyerName}
              </p>
            </div>
          </div>

          <IconButton type="button" label="Close negotiation chat" onClick={() => setActiveChatId(null)} className="rounded-full text-white hover:bg-white/20"><X className="w-5 h-5" /></IconButton>
        </div>

        {/* Product Being Negotiated Banner */}
        <div className="px-5 py-2.5 bg-amber-50/80 border-b border-amber-200/60 flex items-center justify-between gap-3">
          <div className="flex items-center gap-3 min-w-0">
            <img
              src={currentChat.productImage}
              alt={currentChat.productTitle}
              className="w-11 h-11 rounded-lg object-cover border border-amber-200 shrink-0"
            />
            <div className="min-w-0">
              <p className="text-xs font-bold text-slate-900 truncate">
                {currentChat.productTitle}
              </p>
              <div className="flex items-center gap-2 text-xs">
                <span className="text-slate-500">Store List Price: <strong>{formatINR(basePrice)}</strong></span>
                {currentChat.currentAgreedPrice && (
                  <span className="text-emerald-700 font-extrabold bg-emerald-100 px-1.5 py-0.5 rounded text-[11px]">
                    Agreed: {formatINR(currentChat.currentAgreedPrice)}
                  </span>
                )}
              </div>
            </div>
          </div>

          {role !== 'seller' && isAccepted && currentChat.bargainStatus !== 'CLOSED_PURCHASED' && (
            <div className="flex shrink-0 flex-col items-end gap-1">
              <span className="rounded-lg bg-emerald-100 px-2.5 py-1 text-[11px] font-bold text-emerald-800">
                Accepted · {formatINR(currentChat.currentAgreedPrice)}
              </span>
              <Button type="button" disabled={!targetProduct || Number(targetProduct.stock ?? 0) <= 0 || acceptedOfferAlreadyInCart} onClick={() => { if (targetProduct && currentChat.currentAgreedPrice != null) { addToCart(targetProduct, 1, currentChat.currentAgreedPrice, currentChat.currentAgreedOfferId); showToast('Added to cart at your agreed price.', 'success'); } }} className="min-h-10 rounded-lg bg-emerald-600 px-3 py-1.5 text-[11px] font-extrabold text-white hover:bg-emerald-700">{acceptedOfferAlreadyInCart ? 'Added to cart' : 'Add to cart'}</Button>
            </div>
          )}
        </div>

        {/* Chat Message Scrollable Area */}
        <div className="flex-1 p-4 overflow-y-auto space-y-3 bg-slate-50/60">
          <div className="text-center my-1">
            <span className="text-[11px] font-medium text-slate-400 bg-white px-3 py-1 rounded-full border border-slate-200">
              Direct Negotiation for Kurali Local Shoppers
            </span>
          </div>

          {currentChat.messages.length === 0 && (
            <div className="mx-auto max-w-sm rounded-2xl border border-dashed border-amber-300 bg-white p-5 text-center">
              <Tag className="mx-auto mb-2 h-6 w-6 text-amber-600" />
              <p className="text-sm font-bold text-slate-800">Make the seller an offer</p>
              <p className="mt-1 text-xs text-slate-500">Choose a suggested price or enter your own. Nothing is sent until you press Send Offer.</p>
            </div>
          )}
          {currentChat.messages.map((msg) => {
            const isMe =
              (role === 'seller' && msg.senderRole === 'seller') ||
              (role !== 'seller' && msg.senderRole === 'buyer');

            return (
              <div
                key={msg.id}
                className={`flex flex-col ${isMe ? 'items-end' : 'items-start'} space-y-1`}
              >
                <span className="text-[10px] font-semibold text-slate-400 px-1">
                  {msg.senderName} &bull; {msg.timestamp}
                </span>

                <div
                  className={`max-w-[85%] sm:max-w-[75%] rounded-2xl p-3 text-xs leading-relaxed ${
                    isMe
                      ? 'bg-amber-600 text-white rounded-br-xs shadow-xs'
                      : 'bg-white text-slate-800 rounded-bl-xs border border-slate-200 shadow-xs'
                  }`}
                >
                  <p>{msg.text}</p>

                  {/* Bargain Offer Card if attached */}
                  {msg.offer && (
                    <div
                      className={`mt-2.5 p-3 rounded-xl border text-xs ${
                        isMe
                          ? 'bg-white/10 border-white/20 text-white'
                          : 'bg-amber-50 border-amber-200 text-slate-900'
                      }`}
                    >
                      <div className="flex items-center justify-between font-bold mb-1">
                        <span className="flex items-center gap-1">
                          <Tag className="w-3.5 h-3.5" />
                          Price Offer
                        </span>
                        <span
                          className={`text-[10px] px-2 py-0.5 rounded-full font-extrabold uppercase ${
                            msg.offer.status === 'accepted'
                              ? 'bg-emerald-500 text-white'
                              : msg.offer.status === 'rejected'
                              ? 'bg-rose-500 text-white'
                              : 'bg-amber-500 text-white'
                          }`}
                        >
                          {msg.offer.status}
                        </span>
                      </div>

                      <div className="flex items-baseline justify-between my-1">
                        <span className="opacity-80">Offered Rate:</span>
                        <span className="text-base font-black">
                          {formatINR(msg.offer.offeredPrice)}
                        </span>
                      </div>

                      <div className="text-[11px] opacity-75">
                        Savings from original: {formatINR(msg.offer.originalPrice - msg.offer.offeredPrice)} (
                        {Math.round(
                          ((msg.offer.originalPrice - msg.offer.offeredPrice) /
                            msg.offer.originalPrice) *
                            100
                        )}
                        % Off)
                      </div>

                      {/* Action buttons on pending offer */}
                      {msg.offer.status === 'pending' && !isMe && (
                        <div className="mt-2.5 pt-2 border-t border-slate-200/40 flex items-center gap-2">
                          <button
                            onClick={() =>
                              respondToOffer(currentChat.id, msg.offer!.id, 'accept')
                            }
                            className="flex-1 bg-emerald-600 hover:bg-emerald-700 text-white py-1 px-2 rounded-lg font-bold text-[11px] flex items-center justify-center gap-1 transition-colors cursor-pointer"
                          >
                            <CheckCircle2 className="w-3 h-3" /> Accept Offer
                          </button>
                          <button
                            onClick={() => {
                              setCounteringOfferId(msg.offer!.id);
                              setCustomOfferPrice(String(Math.round((msg.offer!.offeredPrice + basePrice) / 2)));
                            }}
                            className="bg-blue-100 hover:bg-blue-200 text-blue-700 py-1 px-2 rounded-lg font-bold text-[11px] flex items-center justify-center gap-1 transition-colors cursor-pointer"
                          >
                            <ArrowRight className="w-3 h-3" /> Counter
                          </button>
                          <button
                            onClick={() =>
                              respondToOffer(currentChat.id, msg.offer!.id, 'reject')
                            }
                            className="bg-rose-100 hover:bg-rose-200 text-rose-700 py-1 px-2 rounded-lg font-bold text-[11px] flex items-center justify-center gap-1 transition-colors cursor-pointer"
                          >
                            <XCircle className="w-3 h-3" /> Decline
                          </button>
                        </div>
                      )}

                    </div>
                  )}
                </div>
              </div>
            );
          })}
        </div>

        {/* Quick Bargain Presets Bar */}
        <div className="px-4 py-2 bg-slate-100 border-t border-slate-200 flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-1.5 text-xs text-slate-600 font-medium">
            <span className="text-[11px] font-bold text-slate-500">Quick Offers:</span>
            <button
              disabled={isOpening || isAccepted}
              onClick={() => setCustomOfferPrice(String(Math.round(basePrice * 0.95)))}
              className="bg-white hover:bg-amber-50 hover:text-amber-700 border border-slate-200 px-2 py-1 rounded-md text-[11px] font-semibold transition-colors cursor-pointer disabled:opacity-40"
            >
              5% Off ({formatINR(Math.round(basePrice * 0.95))})
            </button>
            <button
              disabled={isOpening || isAccepted}
              onClick={() => setCustomOfferPrice(String(Math.round(basePrice * 0.9)))}
              className="bg-white hover:bg-amber-50 hover:text-amber-700 border border-slate-200 px-2 py-1 rounded-md text-[11px] font-semibold transition-colors cursor-pointer disabled:opacity-40"
            >
              10% Off ({formatINR(Math.round(basePrice * 0.9))})
            </button>
            <button
              disabled={isOpening || isAccepted}
              onClick={() => setCustomOfferPrice(String(Math.round(basePrice * 0.85)))}
              className="bg-white hover:bg-amber-50 hover:text-amber-700 border border-slate-200 px-2 py-1 rounded-md text-[11px] font-semibold transition-colors cursor-pointer disabled:opacity-40"
            >
              15% Off ({formatINR(Math.round(basePrice * 0.85))})
            </button>
          </div>

          <div className="flex items-center gap-1">
            {counteringOfferId && (
              <button
                type="button"
                onClick={() => { setCounteringOfferId(null); setCustomOfferPrice(''); }}
                className="text-[10px] font-bold text-slate-500 hover:text-slate-800"
                title="Cancel counter offer"
              >Cancel counter</button>
            )}
            <input
              type="number"
              min="0.01"
              step="0.01"
              placeholder={counteringOfferId ? "₹ Counter" : "₹ Custom"}
              value={customOfferPrice}
              disabled={isOpening}
              onChange={e => setCustomOfferPrice(e.target.value)}
              className="w-20 px-2 py-1 text-xs bg-white border border-slate-200 rounded-md outline-none focus:border-amber-500"
            />
            <Button type="button" onClick={() => { const val = Number(customOfferPrice); if (val > 0 && val < basePrice) handleSendOffer(val); else showToast('Offer must be greater than zero and below the current price.', 'error'); }} disabled={!customOfferPrice || isOpening || isAccepted || Number(customOfferPrice) >= basePrice || Number(customOfferPrice) <= 0} className="min-h-10 rounded-md bg-amber-600 px-2 py-1 text-xs font-bold text-white hover:bg-amber-700">{isAccepted ? 'Offer accepted' : counteringOfferId ? 'Send Counter' : 'Send Offer'}</Button>
          </div>
        </div>

        {/* Message Input Footer */}
        <form
          onSubmit={handleSendTextMessage}
          className="p-3 bg-white border-t border-slate-200 flex items-center gap-2"
        >
          <input
            type="text"
            placeholder={
              role === 'seller'
                ? "Reply to buyer or send counter offer..."
                : "Type message to seller (e.g. Can I get 2 pieces for ₹X?)..."
            }
            value={inputMessage}
            disabled={isOpening}
            onChange={e => setInputMessage(e.target.value)}
            className="flex-1 px-4 py-2 text-xs sm:text-sm bg-slate-50 border border-slate-200 rounded-xl focus:bg-white focus:border-amber-500 focus:ring-2 focus:ring-amber-200 outline-none transition-all"
          />
          <Button type="submit" disabled={!inputMessage.trim() || isOpening} className="min-h-11 rounded-xl bg-gradient-to-r from-amber-500 to-orange-500 p-2.5 text-white hover:from-amber-600 hover:to-orange-600"><Send className="w-4 h-4" /></Button>
        </form>
      </div>
    </div>
  );
};
